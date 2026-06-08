package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.AdvanceWithEmployee
import java.io.File
import java.io.FileOutputStream

object ExportUtil {
    fun exportAdvancesToCsv(context: Context, cycleName: String, advances: List<AdvanceWithEmployee>) {
        try {
            val fileName = "Advances_${cycleName.replace(" ", "_").replace("/", "_")}.csv"
            val file = File(context.cacheDir, fileName)
            val stream = FileOutputStream(file)
            
            // CSV BOM for Excel UTF-8 display compatibility
            stream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            
            val header = "Employee ID,Employee Name,Advance Date,Amount (INR),Status,Remarks\n"
            stream.write(header.toByteArray(Charsets.UTF_8))
            
            for (adv in advances) {
                val empId = "EMP-${1000 + adv.employeeId}"
                val empName = adv.employeeName.replace("\"", "\"\"")
                val dateStr = SalaryCycleUtil.formatMillisDate(adv.advanceDate)
                val status = if (adv.isSettled) "Settled" else "Outstanding"
                val remarks = (adv.remarks ?: "").replace("\"", "\"\"")
                val row = "\"$empId\",\"$empName\",\"$dateStr\",${adv.amount},\"$status\",\"$remarks\"\n"
                stream.write(row.toByteArray(Charsets.UTF_8))
            }
            stream.close()
            
            shareFile(context, file, "text/csv", "Exported Salary Cycle CSV")
        } catch (e: Exception) {
            Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportAdvancesToPdf(context: Context, title: String, subtitle: String, advances: List<AdvanceWithEmployee>, grandTotal: Double) {
        try {
            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Size 72 dpi
            var page = pdfDoc.startPage(pageInfo)
            var canvas = page.canvas
            
            val titlePaint = Paint().apply {
                color = Color.parseColor("#121212")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            
            val infoPaint = Paint().apply {
                color = Color.parseColor("#555555")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            
            val headerPaint = Paint().apply {
                color = Color.parseColor("#1A73E8") // Cool Brand Blue
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#202124")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            
            val linePaint = Paint().apply {
                color = Color.parseColor("#DCDFE6")
                strokeWidth = 1f
            }
            
            var y = 50f
            
            // Header Content
            canvas.drawText(title, 40f, y, titlePaint)
            y += 20f
            canvas.drawText(subtitle, 40f, y, infoPaint)
            y += 15f
            canvas.drawText("Generated on: ${SalaryCycleUtil.formatMillisDate(System.currentTimeMillis())}", 40f, y, infoPaint)
            y += 30f
            
            // Draw Table Headers
            canvas.drawText("Emp ID", 40f, y, headerPaint)
            canvas.drawText("Employee Name", 110f, y, headerPaint)
            canvas.drawText("Date", 280f, y, headerPaint)
            canvas.drawText("Amount", 380f, y, headerPaint)
            canvas.drawText("Status", 450f, y, headerPaint)
            y += 8f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 18f
            
            for (adv in advances) {
                // If we run out of page bounds, create a new page!
                if (y > 760f) {
                    pdfDoc.finishPage(page)
                    page = pdfDoc.startPage(pageInfo)
                    canvas = page.canvas
                    y = 50f
                    // Repeat headers on new page
                    canvas.drawText("Emp ID", 40f, y, headerPaint)
                    canvas.drawText("Employee Name", 110f, y, headerPaint)
                    canvas.drawText("Date", 280f, y, headerPaint)
                    canvas.drawText("Amount", 380f, y, headerPaint)
                    canvas.drawText("Status", 450f, y, headerPaint)
                    y += 8f
                    canvas.drawLine(40f, y, 555f, y, linePaint)
                    y += 18f
                }
                
                val empId = "EMP-${1000 + adv.employeeId}"
                canvas.drawText(empId, 40f, y, bodyPaint)
                canvas.drawText(adv.employeeName, 110f, y, bodyPaint)
                canvas.drawText(SalaryCycleUtil.formatMillisDate(adv.advanceDate), 280f, y, bodyPaint)
                canvas.drawText(SalaryCycleUtil.formatCurrency(adv.amount), 380f, y, bodyPaint)
                canvas.drawText(if (adv.isSettled) "Settled" else "Outstanding", 450f, y, bodyPaint)
                
                y += 10f
                if (!adv.remarks.isNullOrBlank()) {
                    val remarksPaint = Paint(bodyPaint).apply {
                        color = Color.parseColor("#70757A")
                        textSize = 8.5f
                    }
                    canvas.drawText("Remarks: ${adv.remarks}", 110f, y, remarksPaint)
                    y += 10f
                }
                
                canvas.drawLine(40f, y, 555f, y, linePaint)
                y += 18f
            }
            
            // Grand Total
            y += 10f
            val totalPaint = Paint().apply {
                color = Color.parseColor("#121212")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Grand Total: ${SalaryCycleUtil.formatCurrency(grandTotal)}", 350f, y, totalPaint)
            
            pdfDoc.finishPage(page)
            
            val fileName = "${title.replace(" ", "_")}_Report.pdf"
            val file = File(context.cacheDir, fileName)
            val stream = FileOutputStream(file)
            pdfDoc.writeTo(stream)
            pdfDoc.close()
            stream.close()
            
            shareFile(context, file, "application/pdf", "Exported PDF Report")
        } catch (e: Exception) {
            Toast.makeText(context, "PDF export failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "com.aistudio.advancetracker.fileprovider",
            file
        )
        
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }
}
