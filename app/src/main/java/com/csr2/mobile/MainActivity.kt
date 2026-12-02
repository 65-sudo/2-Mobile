package com.csr2.mobile

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {
    private val pickNsb = 10
    private val pickScb = 11
    private val pickNsbJson = 12
    private val pickScbJson = 13
    private var nsbUri: Uri? = null
    private var scbUri: Uri? = null
    private var nsbJsonUri: Uri? = null
    private var scbJsonUri: Uri? = null
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
        }
        val title = TextView(this).apply {
            text = "CSR2 Mobile Packer"
            textSize = 24f
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "Select the NSB and SCB files.\nOutputs save to Downloads/CSR2_Output"
            textSize = 15f
            setPadding(0, 24, 0, 24)
        }
        root.addView(title)
        root.addView(status)
        addButton(root, "Select original NSB") { chooseFile(pickNsb) }
        addButton(root, "Select original SCB") { chooseFile(pickScb) }
        addButton(root, "Verify and unpack NSB + SCB") { runUnpack() }
        addButton(root, "Select NSB.txt to pack") { chooseFile(pickNsbJson) }
        addButton(root, "Select SCB.txt to pack") { chooseFile(pickScbJson) }
        addButton(root, "Pack NSB + SCB") { runPack() }
        setContentView(root)
    }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val button = Button(this).apply { text = label; setOnClickListener { action() } }
        parent.addView(button, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }

    private fun chooseFile(request: Int) {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            setPackage("com.hihonor.filemanager")
        }
        try {
            startActivityForResult(intent, request)
        } catch (e: ActivityNotFoundException) {
            // Fallback for older Honor/Huawei builds using com.huawei.filemanager
            try {
                intent.setPackage("com.huawei.filemanager")
                startActivityForResult(intent, request)
            } catch (e2: ActivityNotFoundException) {
                intent.setPackage(null)
                startActivityForResult(Intent.createChooser(intent, "Select File"), request)
            }
        }
    }

    @Deprecated("Activity result API kept minimal for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            pickNsb -> nsbUri = uri
            pickScb -> scbUri = uri
            pickNsbJson -> nsbJsonUri = uri
            pickScbJson -> scbJsonUri = uri
        }
        status.text = "NSB: ${if (nsbUri != null) "OK" else "-"} | SCB: ${if (scbUri != null) "OK" else "-"}\n" +
            "nsb.txt: ${if (nsbJsonUri != null) "OK" else "-"} | scb.txt: ${if (scbJsonUri != null) "OK" else "-"}"
    }

    private fun read(uri: Uri): ByteArray = contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("Could not read the selected file.")

    private fun write(name: String, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/CSR2_Output"
            // Delete existing file with the same name so Android doesn't rename to "nsb (1)"
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?"
            contentResolver.delete(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                selection,
                arrayOf(name, "$relativePath/")
            )
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create $name in Downloads/CSR2_Output")
            contentResolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                ?: error("Could not write $name")
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CSR2_Output")
            if (!dir.exists()) dir.mkdirs()
            File(dir, name).writeBytes(bytes)
        }
    }

    private fun runUnpack() = work {
        val n = Csr2Container.unpack(read(nsbUri ?: error("Select NSB.")))
        val s = Csr2Container.unpack(read(scbUri ?: error("Select SCB.")))
        write("nsb.txt", n.json)
        write("scb.txt", s.json)
        "Unpacked to Downloads/CSR2_Output/nsb.txt and scb.txt"
    }

    private fun runPack() = work {
        val n = Csr2Container.pack(read(nsbJsonUri ?: error("Select nsb.txt.")))
        val s = Csr2Container.pack(read(scbJsonUri ?: error("Select scb.txt.")))
        write("nsb", n)
        write("scb", s)
        "Packed to Downloads/CSR2_Output/nsb and scb"
    }

    private fun work(block: () -> String) {
        Thread {
            try {
                val message = block()
                runOnUiThread { status.text = message; Toast.makeText(this, "Process finished", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                runOnUiThread { status.text = "ERROR: ${e.message}"; Toast.makeText(this, e.message ?: "Error", Toast.LENGTH_LONG).show() }
            }
        }.start()
    }
}
