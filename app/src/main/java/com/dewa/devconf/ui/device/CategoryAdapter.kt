package com.dewa.devconf.device

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.dewa.devconf.R
import com.dewa.devconf.device.DeviceCategory

class CategoryAdapter(
    private val items: List<DeviceCategory>,
    private val onClick: (DeviceCategory) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.VH>() {

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val title: TextView = itemView.findViewById(R.id.txtTitle)
        val subtitle: TextView = itemView.findViewById(R.id.txtSubtitle)
        val icon: ImageView = itemView.findViewById(R.id.imgIcon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_category_card, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.title.text = when (item) {
            DeviceCategory.TCU -> "TCU"
            DeviceCategory.LAPTOP -> "Laptops"
            DeviceCategory.MOBILE -> "Mobiles"
        }
        holder.subtitle.text = "Tap to scan"
        holder.icon.setImageResource(R.mipmap.ic_launcher)
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size
}


