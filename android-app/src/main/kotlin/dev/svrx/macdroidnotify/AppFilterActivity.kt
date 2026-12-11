package dev.svrx.macdroidnotify

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

@SuppressLint("SetTextI18n")
class AppFilterActivity : Activity() {
    private data class AppEntry(
        val appName: String,
        val packageName: String,
    )

    private lateinit var config: AppConfig
    private lateinit var listContainer: LinearLayout
    private lateinit var summaryText: TextView
    private lateinit var filterToggle: CheckBox
    private lateinit var searchInput: EditText

    private var allApps: List<AppEntry> = emptyList()
    private val selectedPackages = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = AppConfig(this)
        window.statusBarColor = BACKGROUND
        window.navigationBarColor = BACKGROUND

        val saved = config.load()
        selectedPackages.addAll(saved.allowedPackages)
        allApps = loadLaunchableApps()

        buildContentView(saved.appFilterEnabled)
        renderAppList()
    }

    private fun buildContentView(filterEnabled: Boolean) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BACKGROUND)
            setPadding(32, 32, 32, 32)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        root.addView(TextView(this).apply {
            text = "알림 받을 앱 선택"
            textSize = 22f
            setTextColor(TEXT_PRIMARY)
            setPadding(0, 0, 0, 8)
        })

        summaryText = TextView(this).apply {
            textSize = 14f
            setTextColor(TEXT_SECONDARY)
            setPadding(0, 0, 0, 12)
        }
        root.addView(summaryText)

        filterToggle = CheckBox(this).apply {
            text = "선택한 앱의 알림만 Mac으로 보내기"
            textSize = 15f
            setTextColor(TEXT_PRIMARY)
            buttonTintList = ColorStateList.valueOf(ACCENT)
            isChecked = filterEnabled
            setOnCheckedChangeListener { _, isChecked ->
                config.setAppFilterEnabled(isChecked)
                updateSummary()
            }
        }
        root.addView(filterToggle)

        searchInput = EditText(this).apply {
            hint = "앱 이름 또는 패키지명 검색"
            setSingleLine(true)
            setTextColor(TEXT_PRIMARY)
            setHintTextColor(TEXT_MUTED)
            backgroundTintList = ColorStateList.valueOf(BORDER)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    renderAppList(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        root.addView(searchInput)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8, 0, 12)
        }
        val selectAllBtn = Button(this).apply {
            text = "전체 선택"
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(ACCENT)
            setOnClickListener {
                selectedPackages.addAll(allApps.map { it.packageName })
                config.setAllowedPackages(selectedPackages)
                renderAppList(searchInput.text.toString())
            }
        }
        val clearAllBtn = Button(this).apply {
            text = "전체 해제"
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(SURFACE)
            setOnClickListener {
                selectedPackages.clear()
                config.setAllowedPackages(selectedPackages)
                renderAppList(searchInput.text.toString())
            }
        }
        val halfParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, 8, 0)
        }
        buttonRow.addView(selectAllBtn, halfParams)
        buttonRow.addView(clearAllBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(buttonRow)

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scrollView = ScrollView(this).apply {
            addView(listContainer)
        }
        root.addView(
            scrollView,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f),
        )

        setContentView(root)
        updateSummary()
    }

    private fun renderAppList(query: String = "") {
        listContainer.removeAllViews()
        val keyword = query.trim().lowercase()
        val filtered = allApps
            .filter {
                keyword.isEmpty() ||
                    it.appName.lowercase().contains(keyword) ||
                    it.packageName.lowercase().contains(keyword)
            }
            .sortedWith(
                compareByDescending<AppEntry> { selectedPackages.contains(it.packageName) }
                    .thenBy { it.appName.lowercase() },
            )

        for (app in filtered) {
            val checkBox = CheckBox(this).apply {
                text = "${app.appName}\n${app.packageName}"
                textSize = 14f
                setTextColor(TEXT_PRIMARY)
                buttonTintList = ColorStateList.valueOf(ACCENT)
                setPadding(12, 16, 12, 16)
                isChecked = selectedPackages.contains(app.packageName)
                setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        selectedPackages.add(app.packageName)
                    } else {
                        selectedPackages.remove(app.packageName)
                    }
                    config.setAllowedPackages(selectedPackages)
                    updateSummary()
                }
            }
            listContainer.addView(checkBox)
        }
        updateSummary()
    }

    private fun updateSummary() {
        summaryText.text = if (filterToggle.isChecked) {
            "필터 켜짐 · 선택된 앱 ${selectedPackages.size}개 (전체 ${allApps.size}개)"
        } else {
            "필터 꺼짐 · 모든 앱의 알림을 보냅니다 (선택됨 ${selectedPackages.size}개)"
        }
    }

    private fun loadLaunchableApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = packageManager.queryIntentActivities(intent, 0)
        return resolved
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != packageName }
            .map { pkg ->
                val label = runCatching {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                AppEntry(appName = label, packageName = pkg)
            }
    }

    private companion object {
        val BACKGROUND: Int = Color.rgb(12, 18, 26)
        val SURFACE: Int = Color.rgb(25, 34, 46)
        val BORDER: Int = Color.rgb(61, 75, 92)
        val ACCENT: Int = Color.rgb(33, 128, 141)
        val TEXT_PRIMARY: Int = Color.rgb(245, 248, 250)
        val TEXT_SECONDARY: Int = Color.rgb(190, 201, 212)
        val TEXT_MUTED: Int = Color.rgb(135, 150, 164)
    }
}
