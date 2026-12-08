package com.novera.app.ui.world

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.novera.app.R
import com.novera.app.data.MockData
import com.novera.app.ui.adapters.WorldCatAdapter
import com.novera.app.util.Ext

/** WORLD HUB — kategori worldbuilding tingkat Series (lokasi, organisasi, realm, dll). */
class WorldHubActivity : AppCompatActivity() {

    private val world get() = MockData.world

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_world_hub)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val icons = listOf(R.drawable.ic_pin, R.drawable.ic_shield, R.drawable.ic_globe, R.drawable.ic_spark,
            R.drawable.ic_zap, R.drawable.ic_tag, R.drawable.ic_clock, R.drawable.ic_type)
        val labels = resources.getStringArray(R.array.world_cats)
        val cats = labels.mapIndexed { i, l -> l to Pair(icons[i % icons.size], world.world.count { it.cat == l }) }
        val rv = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvCats)
        rv.layoutManager = GridLayoutManager(this, 2)
        rv.adapter = WorldCatAdapter(cats) { label -> Ext.go(this, WorldListActivity::class.java, "cat" to label) }
    }
}
