package com.example.alarm12123

import android.app.Activity
import android.app.AlertDialog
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

        // 只列出"有图标能点开"的App，排除系统底层组件
        val pm = packageManager
        val launchable = pm.getInstalledApplications(0).filter {
            it.enabled && pm.getLaunchIntentForPackage(it.packageName) != null
        }
        val labels = launchable.map { pm.getApplicationLabel(it).toString() }
        packages = launchable.map { it.packageName }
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
