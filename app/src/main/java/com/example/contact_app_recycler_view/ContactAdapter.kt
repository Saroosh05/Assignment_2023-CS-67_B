package com.example.contact_app_recycler_view

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ContactAdapter(
    contacts: List<Contact>,
    private val listener: OnContactActionListener
) : RecyclerView.Adapter<ContactAdapter.ContactViewHolder>() {

    // keep an internal mutable copy to avoid shared-reference issues
    private val contactList: MutableList<Contact> = mutableListOf<Contact>().apply { addAll(contacts) }

    interface OnContactActionListener {
        fun onItemClick(contact: Contact)
        fun onEditClick(contact: Contact)
        fun onDeleteClick(contact: Contact)
    }

    class ContactViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivProfile: ImageView = itemView.findViewById(R.id.ivProfile)
        val tvContactName: TextView = itemView.findViewById(R.id.tvContactName)
        val tvContactPhone: TextView = itemView.findViewById(R.id.tvContactPhone)
        val btnEdit: Button = itemView.findViewById(R.id.btnEdit)
        val btnDelete: Button = itemView.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.activity_item_contact, parent, false)
        return ContactViewHolder(view)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val currentContact = contactList[position]

        holder.tvContactName.text = currentContact.name
        holder.tvContactPhone.text = currentContact.phone

        if (!currentContact.photoUri.isNullOrEmpty()) {
            try {
                holder.ivProfile.setImageURI(Uri.parse(currentContact.photoUri))
            } catch (e: Exception) {
                holder.ivProfile.setImageResource(android.R.drawable.sym_def_app_icon)
            }
        } else {
            holder.ivProfile.setImageResource(android.R.drawable.sym_def_app_icon)
        }

        holder.itemView.setOnClickListener {
            listener.onItemClick(currentContact)
        }

        holder.btnEdit.setOnClickListener {
            listener.onEditClick(currentContact)
        }

        holder.btnDelete.setOnClickListener {
            listener.onDeleteClick(currentContact)
        }
    }

    override fun getItemCount(): Int {
        return contactList.size
    }

    fun updateList(newList: List<Contact>) {
        contactList.clear()
        contactList.addAll(newList)
        notifyDataSetChanged()
    }
}