package com.csr2.mobile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val pickNsb = 10
    private val pickScb = 11
    private val pickNsbJson = 12
    private val pickScbJson = 13
    private val pickFolder = 14
    private var nsbUri: Uri? = null
    private var scbUri: Uri? = null
    private var nsbJsonUri: Uri? = null
    private var scbJsonUri: Uri? = null
    private var folderUri: Uri? = null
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
        status = TextView(this).apply { text = "Selecciona los archivos NSB y SCB."; textSize = 15f; setPadding(0, 24, 0, 24) }
        root.addView(title)
        root.addView(status)
        addButton(root, "Seleccionar NSB original") { chooseFile(pickNsb) }
        addButton(root, "Seleccionar SCB original") { chooseFile(pickScb) }
        addButton(root, "Elegir carpeta de salida") { chooseFolder() }
        addButton(root, "Verificar y desempaquetar NSB + SCB") { runUnpack() }
        addButton(root, "Seleccionar NSB.txt para empaquetar") { chooseFile(pickNsbJson) }
        addButton(root, "Seleccionar SCB.txt para empaquetar") { chooseFile(pickScbJson) }
        addButton(root, "Empaquetar NSB + SCB") { runPack() }
        setContentView(root)
    }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val button = Button(this).apply { text = label; setOnClickListener { action() } }
        parent.addView(button, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }

    private fun chooseFile(request: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, request)
    }

    private fun chooseFolder() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), pickFolder)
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
            pickFolder -> {
                folderUri = uri
                val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                contentResolver.takePersistableUriPermission(uri, flags)
            }
        }
        status.text = "Archivos seleccionados. Carpeta de salida: ${if (folderUri != null) "lista" else "pendiente"}."
    }

    private fun read(uri: Uri): ByteArray = contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: error("No se pudo leer el archivo seleccionado.")

    private fun write(name: String, bytes: ByteArray) {
        val tree = folderUri ?: error("Primero elige una carpeta de salida.")
        val root = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,
            android.provider.DocumentsContract.getTreeDocumentId(tree))
        val resolver = contentResolver
        val doc = android.provider.DocumentsContract.createDocument(resolver, root, "application/octet-stream", name)
            ?: error("No se pudo crear $name")
        resolver.openOutputStream(doc, "w")?.use { it.write(bytes) } ?: error("No se pudo escribir $name")
    }

    private fun runUnpack() = work {
        val n = Csr2Container.unpack(read(nsbUri ?: error("Selecciona NSB.")))
        val s = Csr2Container.unpack(read(scbUri ?: error("Selecciona SCB.")))
        write("nsb.txt", n.json)
        write("scb.txt", s.json)
        "NSB y SCB verificados. HMAC correcto en ambos. JSON extraídos a la carpeta elegida."
    }

    private fun runPack() = work {
        val n = Csr2Container.pack(read(nsbJsonUri ?: error("Selecciona nsb.txt.")))
        val s = Csr2Container.pack(read(scbJsonUri ?: error("Selecciona scb.txt.")))
        // Both are built and self-verified before either output is written.
        write("nsb", n)
        write("scb", s)
        "NSB y SCB empaquetados. HMAC y verificación de ida y vuelta correctos."
    }

    private fun work(block: () -> String) {
        Thread {
            try {
                val message = block()
                runOnUiThread { status.text = message; Toast.makeText(this, "Proceso terminado", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                runOnUiThread { status.text = "ERROR: ${e.message}"; Toast.makeText(this, e.message ?: "Error", Toast.LENGTH_LONG).show() }
            }
        }.start()
    }
}
