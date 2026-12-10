package com.example.alarm12123

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.Toast

/**
 * 多选本机所有App，勾选哪些就监控哪些的通知
 */
class AppPickerActivity : Activity() {

    private lateinit var packages: List<String>   // 与列表项一一对应的包名
    private lateinit var selected: MutableSet<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_picker)

        val prefs = getSharedPreferences(NotifyService.PREFS, MODE_PRIVATE)
        selected = (prefs.getStringSet(NotifyService.KEY_APPS, null)?.toMutableSet()
            ?: mutableSetOf<String>().apply { addAll(NotifyService.TARGET_PACKAGES) })

        // 只列出"有图标能点开"的App，排除系统底层组件。
        // 安卓11+包可见性过滤下，必须用 queryIntentActivities（与 <queries> 声明配套的标准查询方式）
        val pm = packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(launcherIntent, 0)
        // 同一App可能有多个启动入口，按包名去重
        val seen = mutableSetOf<String>()
        val launchable = resolveInfos.mapNotNull { ri ->
            val pkg = ri.activityInfo.packageName
            if (pkg !in seen && seen.add(pkg)) ri else null
        }.filter { it.applicationInfo != null && it.applicationInfo.enabled }
        val labels = launchable.map { ri -> ri.loadLabel(pm).toString() }
        packages = launchable.map { it.activityInfo.packageName }
        // 按名字排序显示，显示格式：应用名（包名）
        val sorted = packages.indices.sortedBy { labels[it].lowercase() }
        val displayList = sorted.map { "${labels[it]}（${packages[it]}）" }
        packages = sorted.map { packages[it] }

        val listView = findViewById<ListView>(R.id.listApps)
        listView.choiceMode = ListView.CHOICE_MODE_MULTIPLE
        listView.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_multiple_choice, displayList
        )
        packages.forEachIndexed { i, p -> listView.setItemChecked(i, p in selected) }

        findViewById<Button>(R.id.btnPickOk).setOnClickListener {
            val picked = mutableSetOf<String>()
            packages.forEachIndexed { i, p -> if (listView.isItemChecked(i)) picked.add(p) }
            // getStringSet 的已知坑：必须换一个新 HashSet 再写入，否则修改不生效
            prefs.edit().putStringSet(NotifyService.KEY_APPS, HashSet(picked)).apply()
            Toast.makeText(this, "已选择 ${picked.size} 个App进行监控", Toast.LENGTH_SHORT).show()
            finish()
        }

        findViewById<Button>(R.id.btnPickDefault).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("恢复默认")
                .setMessage("清空当前选择，恢复为只监控交管12123？")
                .setPositiveButton("确定") { _, _ ->
                    prefs.edit().putStringSet(NotifyService.KEY_APPS, HashSet(NotifyService.TARGET_PACKAGES)).apply()
                    Toast.makeText(this, "已恢复默认（仅12123）", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }
}
