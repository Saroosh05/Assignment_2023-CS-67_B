package com.example.contact_app_recycler_view

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity(), ContactAdapter.OnContactActionListener {
    private lateinit var etName: EditText
    private lateinit var etPhone: EditText
    private lateinit var btnSave: Button
    private lateinit var btnLoadContacts: Button
    private lateinit var recyclerViewContacts: RecyclerView
    private lateinit var btnChoosePhoto: Button
    private lateinit var btnRemovePhoto: Button
    private lateinit var ivSelectedImage: ImageView
    private lateinit var svSearch: SearchView
    private lateinit var btnSortAsc: Button
    private lateinit var btnSortDesc: Button

    private lateinit var contactAdapter: ContactAdapter
    private val contactList = mutableListOf<Contact>() // master list
    private val displayedList = mutableListOf<Contact>() // shown in adapter (for search/filter)

    private var selectedImageUri: Uri? = null

    // edit dialog temporary holders
    private var currentEditPosition: Int = -1
    private var currentEditTempUri: Uri? = null
    private var currentEditImageView: ImageView? = null
    private lateinit var pickImageForEditLauncher: ActivityResultLauncher<String>

    // for contact loading permission request
    private val requestContactsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                loadContactsFromPhone()
            } else {
                Toast.makeText(this, "Contacts permission denied", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Initialize UI components
        etName = findViewById(R.id.etName)
        etPhone = findViewById(R.id.etPhone)
        btnSave = findViewById(R.id.btnSave)
        btnLoadContacts = findViewById(R.id.btnLoadContacts)
        recyclerViewContacts = findViewById(R.id.recyclerViewContacts)

        btnChoosePhoto = findViewById(R.id.btnChoosePhoto)
        btnRemovePhoto = findViewById(R.id.btnRemovePhoto)
        ivSelectedImage = findViewById(R.id.ivSelectedImage)
        svSearch = findViewById(R.id.svSearch)
        btnSortAsc = findViewById(R.id.btnSortAsc)
        btnSortDesc = findViewById(R.id.btnSortDesc)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Setup RecyclerView
        // Adapter works on displayedList so we can search/filter without losing master list
        displayedList.addAll(contactList)
        contactAdapter = ContactAdapter(displayedList, this)
        recyclerViewContacts.layoutManager = LinearLayoutManager(this)
        recyclerViewContacts.adapter = contactAdapter

        // Button Click Listeners
        btnSave.setOnClickListener {
            saveContact()
        }

        btnLoadContacts.setOnClickListener {
            checkPermissionAndLoadContacts()
        }

        // Image picker for adding contact
        val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            selectedImageUri = uri
            if (uri != null) {
                ivSelectedImage.setImageURI(uri)
            } else {
                ivSelectedImage.setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }

        // Image picker for edit dialog (store temporary uri and update the preview)
        pickImageForEditLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            currentEditTempUri = uri
            if (uri != null) {
                currentEditImageView?.setImageURI(uri)
            } else {
                currentEditImageView?.setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }

        btnChoosePhoto.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnRemovePhoto.setOnClickListener {
            selectedImageUri = null
            ivSelectedImage.setImageResource(android.R.drawable.sym_def_app_icon)
        }

        // Search
        svSearch.isSubmitButtonEnabled = true
        svSearch.setIconifiedByDefault(false)
        svSearch.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                filterAndUpdate(query)
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                filterAndUpdate(newText)
                return true
            }
        })

        // no explicit search button; SearchView submit and text change are handled above

        // Sorting
        btnSortAsc.setOnClickListener {
            contactList.sortBy { it.name.lowercase() }
            applyCurrentFilter()
        }

        btnSortDesc.setOnClickListener {
            contactList.sortByDescending { it.name.lowercase() }
            applyCurrentFilter()
        }
    }

    private fun saveContact() {
        val name = etName.text.toString().trim()
        val phone = etPhone.text.toString().trim()

        if (!validateInputs(name, phone, etName, etPhone)) {
            return
        }

        val newContact = Contact(name, phone, selectedImageUri?.toString())
        // add to front so saved contacts appear first
        contactList.add(0, newContact)
        // update displayed list as well (respecting current search/filter)
        applyCurrentFilter()
        recyclerViewContacts.scrollToPosition(0)

        Toast.makeText(this, "Contact saved successfully", Toast.LENGTH_SHORT).show()

        etName.text.clear()
        etPhone.text.clear()
        etName.requestFocus()
        selectedImageUri = null
        ivSelectedImage.setImageResource(android.R.drawable.sym_def_app_icon)
    }

    private fun validateInputs(name: String, phone: String, nameInput: EditText, phoneInput: EditText): Boolean {
        var isValid = true

        if (name.isEmpty()) {
            nameInput.error = "Name is required"
            isValid = false
        }

        if (phone.isEmpty()) {
            phoneInput.error = "Phone number is required"
            isValid = false
        } else if (phone.length < 10 || !phone.all { it.isDigit() || it == '+' }) {
            phoneInput.error = "Enter valid phone number"
            isValid = false
        }

        return isValid
    }

    override fun onItemClick(contact: Contact) {
        Toast.makeText(this, "Contact: ${contact.name}\nPhone: ${contact.phone}", Toast.LENGTH_SHORT).show()
    }

    override fun onEditClick(contact: Contact) {
        val position = contactList.indexOf(contact)
        if (position >= 0) showEditDialog(position)
    }

    override fun onDeleteClick(contact: Contact) {
        val position = contactList.indexOf(contact)
        if (position >= 0) showDeleteDialog(position)
    }

    private fun showDeleteDialog(position: Int) {
        AlertDialog.Builder(this)
            .setTitle("Delete Contact")
            .setMessage("Are you sure you want to delete this contact?")
            .setPositiveButton("Yes") { _, _ ->
                contactList.removeAt(position)
                applyCurrentFilter()
                Toast.makeText(this, "Contact deleted", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun applyCurrentFilter() {
        val query = svSearch.query?.toString()
        if (query.isNullOrBlank()) {
            displayedList.clear()
            displayedList.addAll(contactList)
        } else {
            val q = query.lowercase()
            val filtered = contactList.filter {
                it.name.lowercase().contains(q) || it.phone.contains(q)
            }
            displayedList.clear()
            displayedList.addAll(filtered)
        }
        contactAdapter.updateList(displayedList)
    }

    private fun filterAndUpdate(query: String?) {
        if (query.isNullOrBlank()) {
            displayedList.clear()
            displayedList.addAll(contactList)
        } else {
            val q = query.lowercase()
            val filtered = contactList.filter {
                it.name.lowercase().contains(q) || it.phone.contains(q)
            }
            displayedList.clear()
            displayedList.addAll(filtered)
        }
        contactAdapter.updateList(displayedList)
    }

    private fun checkPermissionAndLoadContacts() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED -> {
                loadContactsFromPhone()
            }
            shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS) -> {
                AlertDialog.Builder(this)
                    .setTitle("Permission Required")
                    .setMessage("This app needs permission to read your contacts to display them.")
                    .setPositiveButton("Grant") { _, _ ->
                        requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
                    }
                    .setNegativeButton("Deny", null)
                    .show()
            }
            else -> {
                requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
            }
        }
    }

    private fun loadContactsFromPhone() {
        val loadedContacts = mutableListOf<Contact>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
        )

        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val phoneIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (it.moveToNext()) {
                val name = it.getString(nameIndex) ?: ""
                val phone = it.getString(phoneIndex) ?: ""

                if (name.isNotBlank() && phone.isNotBlank()) {
                    val photoIndex = try { it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI) } catch (e: Exception) { -1 }
                    val photo = if (photoIndex >= 0) it.getString(photoIndex) else null
                    loadedContacts.add(Contact(name, phone, photo))
                }
            }
        }

        if (loadedContacts.isEmpty()) {
            Toast.makeText(this, "No contacts found on your phone", Toast.LENGTH_SHORT).show()
            return
        }

        contactList.clear()
        contactList.addAll(loadedContacts)
        applyCurrentFilter()

        Toast.makeText(this, "${loadedContacts.size} contacts loaded", Toast.LENGTH_SHORT).show()
    }

    private fun showEditDialog(position: Int) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.activity_dialog_edit_item, null)
        val etEditName = dialogView.findViewById<EditText>(R.id.etEditName)
        val etEditPhone = dialogView.findViewById<EditText>(R.id.etEditPhone)
        val ivEditProfile = dialogView.findViewById<ImageView>(R.id.ivEditProfile)
        val btnEditChoosePhoto = dialogView.findViewById<Button>(R.id.btnEditChoosePhoto)
        val btnEditRemovePhoto = dialogView.findViewById<Button>(R.id.btnEditRemovePhoto)

        val contact = contactList[position]
        etEditName.setText(contact.name)
        etEditPhone.setText(contact.phone)
        currentEditPosition = position
        currentEditTempUri = contact.photoUri?.let { Uri.parse(it) }
        currentEditImageView = ivEditProfile

        if (currentEditTempUri != null) {
            ivEditProfile.setImageURI(currentEditTempUri)
        } else {
            ivEditProfile.setImageResource(android.R.drawable.sym_def_app_icon)
        }

        btnEditChoosePhoto.setOnClickListener {
            pickImageForEditLauncher.launch("image/*")
        }

        btnEditRemovePhoto.setOnClickListener {
            currentEditTempUri = null
            ivEditProfile.setImageResource(android.R.drawable.sym_def_app_icon)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Edit Contact")
            .setView(dialogView)
            .setPositiveButton("Update", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val updatedName = etEditName.text.toString().trim()
            val updatedPhone = etEditPhone.text.toString().trim()

            if (validateInputs(updatedName, updatedPhone, etEditName, etEditPhone)) {
                contact.name = updatedName
                contact.phone = updatedPhone
                contact.photoUri = currentEditTempUri?.toString()
                applyCurrentFilter()
                Toast.makeText(this, "Contact updated", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                // clear temporary edit state
                currentEditPosition = -1
                currentEditTempUri = null
                currentEditImageView = null
            }
        }
    }
}