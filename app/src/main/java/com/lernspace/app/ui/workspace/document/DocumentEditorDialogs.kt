package com.lernspace.app.ui.workspace.document

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.lernspace.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream


// ── TABLE INSERT DIALOG ───────────────────────────────────────────────────────
@Composable
fun ParagraphSpacingDialog(
    initialBeforePt: Int,
    initialAfterPt: Int,
    onDismiss: () -> Unit,
    onApply: (beforePt: Int, afterPt: Int) -> Unit
) {
    var beforePt by remember { mutableIntStateOf(initialBeforePt.coerceIn(0, 48)) }
    var afterPt by remember { mutableIntStateOf(initialAfterPt.coerceIn(0, 48)) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 8.dp,
            modifier = Modifier.widthIn(min = 300.dp, max = 380.dp).wrapContentHeight()
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.FormatLineSpacing, null, tint = AccentBlue)
                    Text("Spasi Antar Paragraf", style = MaterialTheme.typography.titleMedium, color = LernspaceDark)
                }

                // Quick presets
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "Rapat (0pt)" to (0 to 0),
                        "Sedang (6pt)" to (0 to 6),
                        "GDocs (10pt)" to (0 to 10),
                        "Lega (12pt)" to (6 to 12)
                    ).forEach { (label, pair) ->
                        val active = beforePt == pair.first && afterPt == pair.second
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) AccentBlue.copy(0.14f) else Color.Transparent,
                            border = BorderStroke(1.dp, if (active) AccentBlue else LernspaceBorder),
                            modifier = Modifier.weight(1f).clickable {
                                beforePt = pair.first
                                afterPt = pair.second
                            }
                        ) {
                            Box(Modifier.padding(vertical = 6.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) AccentBlue else LernspaceTextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Sebelum paragraf (pt)", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconButton(onClick = { beforePt = (beforePt - 2).coerceAtLeast(0) }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Remove, null, Modifier.size(16.dp))
                        }
                        Text("${beforePt}pt", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        IconButton(onClick = { beforePt = (beforePt + 2).coerceAtMost(48) }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Setelah paragraf (pt)", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconButton(onClick = { afterPt = (afterPt - 2).coerceAtLeast(0) }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Remove, null, Modifier.size(16.dp))
                        }
                        Text("${afterPt}pt", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        IconButton(onClick = { afterPt = (afterPt + 2).coerceAtMost(48) }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Batal", color = LernspaceTextSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(beforePt, afterPt) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                    ) {
                        Text("Terapkan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TableInsertDialog(onDismiss: () -> Unit, onInsert: (Int, Int) -> Unit) {
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 8.dp,
            modifier = Modifier.widthIn(min = 300.dp, max = 380.dp).wrapContentHeight()
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.TableChart, null, tint = AccentBlue)
                    Text("Sisipkan Tabel", style = MaterialTheme.typography.titleMedium, color = LernspaceDark)
                }
                val pr = rows.coerceAtMost(5)
                val pc = cols.coerceAtMost(6)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    repeat(pr) { r ->
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(pc) {
                                Box(
                                    Modifier
                                        .height(18.dp)
                                        .weight(1f)
                                        .background(
                                            if (r == 0) AccentBlue.copy(0.2f) else Color(0xFFE2E8F0),
                                            RoundedCornerShape(2.dp)
                                        )
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Baris", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconButton(onClick = { if (rows > 1) rows-- }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Remove, null, Modifier.size(16.dp))
                        }
                        Text("$rows", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        IconButton(onClick = { if (rows < 25) rows++ }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Kolom", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconButton(onClick = { if (cols > 1) cols-- }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Remove, null, Modifier.size(16.dp))
                        }
                        Text("$cols", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        IconButton(onClick = { if (cols < 10) cols++ }, Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Batal", color = LernspaceTextSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onInsert(rows, cols) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                    ) {
                        Text("Sisipkan ${rows}×${cols}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
