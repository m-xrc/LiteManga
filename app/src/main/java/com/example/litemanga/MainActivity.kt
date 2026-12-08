package com.example.litemanga

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val items = mutableListOf<Api.Manga>()
    private lateinit var adapter: RecyclerView.Adapter<*>
    private var inLibrary = false

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(8.dp, 24.dp, 8.dp, 0) }
        val bar = LinearLayout(this)
        val search = EditText(this).apply {
            hint = "Search manga"; setHintTextColor(0xFF888888.toInt()); setTextColor(-1); maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT; imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val lib = Button(this).apply { text = "Library" }
        bar.addView(search, LinearLayout.LayoutParams(0, -2, 1f)); bar.addView(lib)
        val rv = RecyclerView(this).apply { layoutManager = GridLayoutManager(this@MainActivity, 3) }
        root.addView(bar); root.addView(rv, LinearLayout.LayoutParams(-1, -1))
        setContentView(root)

        adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
                val box = LinearLayout(p.context).apply { orientation = LinearLayout.VERTICAL; setPadding(4.dp, 4.dp, 4.dp, 8.dp); layoutParams = ViewGroup.LayoutParams(-1, -2) }
                box.addView(ImageView(p.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(0xFF2A2933.toInt()) }, LinearLayout.LayoutParams(-1, 150.dp))
                box.addView(TextView(p.context).apply { setTextColor(-1); textSize = 12f; maxLines = 2; gravity = Gravity.START })
                return object : RecyclerView.ViewHolder(box) {}
            }
            override fun getItemCount() = items.size
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
                val m = items[i]; val box = h.itemView as LinearLayout
                (box.getChildAt(0) as ImageView).load(m.cover) { crossfade(false) }
                (box.getChildAt(1) as TextView).text = m.title
                box.setOnClickListener {
                    startActivity(Intent(this@MainActivity, DetailActivity::class.java)
                        .putExtra("id", m.id).putExtra("title", m.title).putExtra("cover", m.cover))
                }
            }
        }
        rv.adapter = adapter
        search.setOnEditorActionListener { _, _, _ -> inLibrary = false; load(search.text.toString()); true }
        lib.setOnClickListener { inLibrary = !inLibrary; if (inLibrary) showLib() else load("") ; lib.text = if (inLibrary) "Browse" else "Library" }
        load("")
    }

    override fun onResume() { super.onResume(); if (inLibrary) showLib() }

    private fun showLib() { items.clear(); items.addAll(Lib.all(this)); adapter.notifyDataSetChanged() }

    private fun load(q: String) = lifecycleScope.launch {
        try { val r = Api.manga(q); items.clear(); items.addAll(r); adapter.notifyDataSetChanged() }
        catch (e: Exception) { Toast.makeText(this@MainActivity, "${e.javaClass.simpleName}: ${e.message}", Toast.LENGTH_LONG).show() }
    }
}
