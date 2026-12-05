package com.hackathon.aegis.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.hackathon.aegis.R
import com.hackathon.aegis.core.DocScanner
import com.hackathon.aegis.databinding.FragmentDocScanBinding
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DocScanFragment : Fragment() {

    private var _binding: FragmentDocScanBinding? = null
    private val binding get() = _binding!!

    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { handleUri(it) }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDocScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnPick.setOnClickListener { pickFile.launch("*/*") }
    }

    private fun handleUri(uri: Uri) {
        binding.txtDocName.text = fileName(uri)
        binding.txtDocName.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            val text = try {
                withContext(Dispatchers.IO) { extractText(uri) }
            } catch (e: Exception) {
                null
            }
            if (text == null) {
                Toast.makeText(requireContext(), getString(R.string.doc_error), Toast.LENGTH_LONG).show()
                return@launch
            }
            val findings = DocScanner.scan(text)
            val score = DocScanner.riskScore(findings)
            binding.cardDocResult.visibility = View.VISIBLE
            binding.txtDocScore.text = getString(R.string.doc_score_fmt, score)
            binding.txtDocScore.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    when {
                        score >= 50 -> R.color.red
                        score >= 20 -> R.color.amber
                        else -> R.color.green
                    }
                )
            )
            binding.txtDocFindings.text = if (findings.isEmpty()) {
                getString(R.string.doc_clean)
            } else {
                findings.joinToString("\n\n") { f ->
                    "\u2022 ${f.category}: ${f.masked}\n  ${f.suggestion}"
                }
            }
        }
    }

    private suspend fun extractText(uri: Uri): String? = withContext(Dispatchers.IO) {
        val cr = requireContext().contentResolver
        val mime = cr.getType(uri) ?: ""
        if (mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")) {
            cr.openInputStream(uri)?.use { input ->
                PDDocument.load(input).use { doc ->
                    PDFTextStripper().getText(doc)
                }
            }
        } else {
            cr.openInputStream(uri)?.use { it.readBytes().decodeToString() }
        }
    }

    private fun fileName(uri: Uri): String {
        return try {
            val cursor = requireContext().contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )
            cursor?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            } ?: (uri.lastPathSegment ?: "document")
        } catch (e: Exception) {
            uri.lastPathSegment ?: "document"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
