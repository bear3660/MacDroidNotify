import Foundation
import MacDroidNotifyCore
import UserNotifications

final class NotificationPresenter: NSObject, UNUserNotificationCenterDelegate {
    private static let androidThreadIdentifierPrefix = "dev.svrx.macdroidnotify.android."
    private static let androidCategoryIdentifier = "dev.svrx.macdroidnotify.android.category"
    private static let androidIdentifierPrefix = "android-"
    private static let dismissPollIntervalSeconds: TimeInterval = 2.5
    private static let deliveredGracePeriodSeconds: TimeInterval = 2.5

    var onNotificationDismissed: ((String) -> Void)?

    private let center = UNUserNotificationCenter.current()
    private var activeAndroidIds: Set<String> = []
    private var presentedAt: [String: Date] = [:]
    private var dismissPollTimer: Timer?

    override init() {
        super.init()
        center.delegate = self
        registerCategories()
    }

    deinit {
        dismissPollTimer?.invalidate()
    }

    func requestAuthorization() {
        center.requestAuthorization(options: [.alert, .sound]) { _, _ in }
    }

    func present(
        payload: NotificationPayload,
        trackDismissal: Bool = true,
        completion: ((Result<Void, Error>) -> Void)? = nil
    ) {
        let content = UNMutableNotificationContent()
        content.title = payload.title.isEmpty ? payload.appName : payload.title
        content.subtitle = payload.appName
        content.body = payload.text
        content.sound = .default
        let threadSuffix = payload.packageName.isEmpty ? "default" : payload.packageName
        content.threadIdentifier = "\(Self.androidThreadIdentifierPrefix)\(threadSuffix)"
        if trackDismissal {
            content.categoryIdentifier = Self.androidCategoryIdentifier
        }

        let identifier = "\(Self.androidIdentifierPrefix)\(payload.id)"
        if trackDismissal {
            DispatchQueue.main.async { [weak self] in
                self?.trackActive(id: payload.id)
            }
        }

        let request = UNNotificationRequest(
            identifier: identifier,
            content: content,
            trigger: nil
        )
        center.add(request) { [weak self] error in
            if let error {
                if trackDismissal {
                    DispatchQueue.main.async {
                        self?.untrackActive(id: payload.id)
                    }
                }
                completion?(.failure(error))
            } else {
                completion?(.success(()))
            }
        }
    }

    func remove(id: String) {
        DispatchQueue.main.async { [weak self] in
            self?.untrackActive(id: id)
        }
        let identifier = "\(Self.androidIdentifierPrefix)\(id)"
        center.removeDeliveredNotifications(withIdentifiers: [identifier])
        center.removePendingNotificationRequests(withIdentifiers: [identifier])
    }

    func presentLocalTest(completion: ((Result<Void, Error>) -> Void)? = nil) {
        present(
            payload: NotificationPayload(
                id: "mac-test-\(Int(Date().timeIntervalSince1970 * 1000))",
                packageName: "dev.svrx.macdroidnotify.app",
                appName: "MacDroid Notify",
                title: "Mac 알림 테스트",
                text: "MacDroid Notify가 macOS 알림을 표시할 수 있는지 확인합니다.",
                timestampMillis: Int64(Date().timeIntervalSince1970 * 1000)
            ),
            trackDismissal: false,
            completion: completion
        )
    }

    func notificationStatus(completion: @escaping (String) -> Void) {
        center.getNotificationSettings { settings in
            let lines = [
                "권한: \(settings.authorizationStatus.koreanDescription)",
                "알림 표시: \(settings.alertSetting.koreanDescription)",
                "소리: \(settings.soundSetting.koreanDescription)",
                "배지: \(settings.badgeSetting.koreanDescription)",
                "알림 센터: \(settings.notificationCenterSetting.koreanDescription)",
                "잠금 화면: \(settings.lockScreenSetting.koreanDescription)",
            ]
            completion(lines.joined(separator: "\n"))
        }
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        guard response.actionIdentifier == UNNotificationDismissActionIdentifier else { return }
        let identifier = response.notification.request.identifier
        await MainActor.run {
            self.handleDismissedIdentifier(identifier)
        }
    }

    private func registerCategories() {
        let category = UNNotificationCategory(
            identifier: Self.androidCategoryIdentifier,
            actions: [],
            intentIdentifiers: [],
            options: [.customDismissAction]
        )
        center.setNotificationCategories([category])
    }

    private func trackActive(id: String) {
        activeAndroidIds.insert(id)
        presentedAt[id] = Date()
        ensurePollTimerRunning()
    }

    private func untrackActive(id: String) {
        activeAndroidIds.remove(id)
        presentedAt.removeValue(forKey: id)
        stopPollTimerIfIdle()
    }

    private func handleDismissedIdentifier(_ identifier: String) {
        guard identifier.hasPrefix(Self.androidIdentifierPrefix) else { return }
        let rawId = String(identifier.dropFirst(Self.androidIdentifierPrefix.count))
        guard activeAndroidIds.remove(rawId) != nil else { return }
        presentedAt.removeValue(forKey: rawId)
        stopPollTimerIfIdle()
        onNotificationDismissed?(rawId)
    }

    private func ensurePollTimerRunning() {
        guard dismissPollTimer == nil else { return }
        let timer = Timer(
            timeInterval: Self.dismissPollIntervalSeconds,
            repeats: true
        ) { [weak self] _ in
            self?.checkDeliveredNotifications()
        }
        RunLoop.main.add(timer, forMode: .common)
        dismissPollTimer = timer
    }

    private func stopPollTimerIfIdle() {
        guard activeAndroidIds.isEmpty else { return }
        dismissPollTimer?.invalidate()
        dismissPollTimer = nil
    }

    private func checkDeliveredNotifications() {
        guard !activeAndroidIds.isEmpty else {
            stopPollTimerIfIdle()
            return
        }
        center.getDeliveredNotifications { [weak self] delivered in
            let deliveredIds = Set(
                delivered.compactMap { notification -> String? in
                    let identifier = notification.request.identifier
                    guard identifier.hasPrefix(Self.androidIdentifierPrefix) else { return nil }
                    return String(identifier.dropFirst(Self.androidIdentifierPrefix.count))
                }
            )
            DispatchQueue.main.async {
                guard let self else { return }
                let now = Date()
                var dismissedIds: [String] = []
                for id in self.activeAndroidIds {
                    if deliveredIds.contains(id) { continue }
                    if let addedAt = self.presentedAt[id],
                       now.timeIntervalSince(addedAt) < Self.deliveredGracePeriodSeconds {
                        continue
                    }
                    dismissedIds.append(id)
                }
                for id in dismissedIds {
                    self.activeAndroidIds.remove(id)
                    self.presentedAt.removeValue(forKey: id)
                    self.onNotificationDismissed?(id)
                }
                self.stopPollTimerIfIdle()
            }
        }
    }
}

private extension UNAuthorizationStatus {
    var koreanDescription: String {
        switch self {
        case .notDetermined:
            return "아직 요청 안 됨"
        case .denied:
            return "거부됨"
        case .authorized:
            return "허용됨"
        case .provisional:
            return "임시 허용"
        case .ephemeral:
            return "임시 세션 허용"
        @unknown default:
            return "알 수 없음"
        }
    }
}

private extension UNNotificationSetting {
    var koreanDescription: String {
        switch self {
        case .notSupported:
            return "지원 안 됨"
        case .disabled:
            return "꺼짐"
        case .enabled:
            return "켜짐"
        @unknown default:
            return "알 수 없음"
        }
    }
}
