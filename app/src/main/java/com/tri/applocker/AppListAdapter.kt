package com.tri.applocker

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.recyclerview.widget.RecyclerView

data class AppItem(
    val appName: String,
    val packageName: String,
    val icon: Drawable,
    var isLocked: Boolean
)

class AppListAdapter(
    private val onToggleLock: (AppItem, Boolean) -> Unit
) : RecyclerView.Adapter<AppListAdapter.AppViewHolder>() {

    private val allItems = ArrayList<AppItem>()
    private val visibleItems = ArrayList<AppItem>()
    private var currentQuery: String = ""

    fun submitList(items: List<AppItem>) {
        allItems.clear()
        allItems.addAll(items)
        filter(currentQuery)
    }

    fun filter(query: String) {
        currentQuery = query.trim()
        visibleItems.clear()
        if (currentQuery.isEmpty()) {
            visibleItems.addAll(allItems)
        } else {
            val lower = currentQuery.lowercase()
            for (item in allItems) {
                if (item.appName.lowercase().contains(lower) ||
                    item.packageName.lowercase().contains(lower)
                ) {
                    visibleItems.add(item)
                }
            }
        }
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val item = visibleItems[position]
        holder.ivIcon.setImageDrawable(item.icon)
        holder.tvAppName.text = item.appName
        holder.tvPackageName.text = item.packageName

        holder.switchLock.setOnCheckedChangeListener(null)
        holder.switchLock.isChecked = item.isLocked

        val toggleAction = { newState: Boolean ->
            item.isLocked = newState
            onToggleLock(item, newState)
        }

        holder.switchLock.setOnCheckedChangeListener { _, isChecked ->
            toggleAction(isChecked)
        }

        holder.itemView.setOnClickListener {
            val nextState = !holder.switchLock.isChecked
            holder.switchLock.isChecked = nextState
        }
    }

    override fun getItemCount(): Int = visibleItems.size

    class AppViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivAppIcon)
        val tvAppName: TextView = view.findViewById(R.id.tvAppName)
        val tvPackageName: TextView = view.findViewById(R.id.tvPackageName)
        val switchLock: SwitchCompat = view.findViewById(R.id.switchLockApp)
    }
}
