package com.paliganj.kidcodestudio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paliganj.kidcodestudio.R
import com.paliganj.kidcodestudio.engine.CodeExecutionEngine
import com.paliganj.kidcodestudio.engine.ExecutionResult
import com.paliganj.kidcodestudio.storage.FileStorageManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import java.io.File

/**
 * Console layout mode: Side-by-Side (vertical splitter) or Stacked (horizontal splitter).
 */
enum class ConsoleLayoutMode {
    SIDE_BY_SIDE,
    STACKED
}

/**
 * Helper to count leading indentation spaces.
 */
fun countLeadingSpaces(line: String): Int {
    var count = 0
    for (ch in line) {
        if (ch == ' ') count++
        else if (ch == '\t') count += 4
        else break
    }
    return count
}

/**
 * Calculates auto-indentation when Enter ('\n') is pressed in Python code.
 * If previous line ends with ':', increases indentation level by 4 spaces.
 * Otherwise, maintains previous line's indentation level.
 */
fun calculateAutoIndentedText(
    oldValue: TextFieldValue,
    newValue: TextFieldValue
): TextFieldValue {
    val oldText = oldValue.text
    val newText = newValue.text

    if (newText.length == oldText.length + 1) {
        val cursorPosition = newValue.selection.start
        if (cursorPosition > 0 && newText[cursorPosition - 1] == '\n') {
            val textBeforeNewline = newText.substring(0, cursorPosition - 1)
            val lastNewlineIndex = textBeforeNewline.lastIndexOf('\n')
            val prevLine = if (lastNewlineIndex != -1) {
                textBeforeNewline.substring(lastNewlineIndex + 1)
            } else {
                textBeforeNewline
            }

            var indentCount = countLeadingSpaces(prevLine)

            val trimmedPrevLine = prevLine.trim()
            if (trimmedPrevLine.endsWith(":")) {
                indentCount += 4
            }

            if (indentCount > 0) {
                val indentSpaces = " ".repeat(indentCount)
                val textAfterNewline = newText.substring(cursorPosition)
                val finalInsertedText = textBeforeNewline + "\n" + indentSpaces + textAfterNewline
                val newCursorPos = cursorPosition + indentCount

                return TextFieldValue(
                    text = finalInsertedText,
                    selection = TextRange(newCursorPos)
                )
            }
        }
    }
    return newValue
}

/**
 * Detects foldable block regions in Python code.
 * Returns map of startLineIndex -> endLineIndex
 */
fun detectPythonFoldRegions(lines: List<String>): Map<Int, Int> {
    val foldMap = mutableMapOf<Int, Int>()
    val n = lines.size

    for (i in 0 until n) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.endsWith(":") || trimmed.startsWith("def ") || trimmed.startsWith("class ")) {
            val baseIndent = countLeadingSpaces(line)
            var end = i
            for (j in (i + 1) until n) {
                val next = lines[j]
                if (next.isBlank()) continue
                val nextIndent = countLeadingSpaces(next)
                if (nextIndent > baseIndent) {
                    end = j
                } else {
                    break
                }
            }
            if (end > i) {
                foldMap[i] = end
            }
        }
    }
    return foldMap
}

/**
 * Syntax VisualTransformation for coloring Python code in the editor with Code Folding support.
 */
class PythonSyntaxVisualTransformation(
    private val foldedLineIndices: Set<Int>,
    private val foldRegions: Map<Int, Int>
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val originalCode = text.text
        val lines = originalCode.lines()
        val builder = AnnotatedString.Builder()

        val hiddenLineIndices = mutableSetOf<Int>()
        for (start in foldedLineIndices) {
            val end = foldRegions[start]
            if (end != null) {
                for (k in (start + 1)..end) {
                    hiddenLineIndices.add(k)
                }
            }
        }

        val originalToTransformedOffset = IntArray(originalCode.length + 1)
        val transformedToOriginalOffset = mutableListOf<Int>()

        var currentOrigOffset = 0
        var currentTransformedOffset = 0

        for (lineIndex in lines.indices) {
            val lineStr = lines[lineIndex]
            val lineLen = lineStr.length
            val hasNewline = lineIndex < lines.size - 1
            val fullLineLen = lineLen + if (hasNewline) 1 else 0

            if (lineIndex in hiddenLineIndices) {
                // Line is hidden due to code fold above
                for (o in 0 until fullLineLen) {
                    originalToTransformedOffset[currentOrigOffset + o] = currentTransformedOffset
                }
                currentOrigOffset += fullLineLen
            } else {
                // Line is visible
                val highlightedLine = highlightPythonSyntaxLine(lineStr)
                for (o in 0 until lineLen) {
                    originalToTransformedOffset[currentOrigOffset + o] = currentTransformedOffset + o
                    transformedToOriginalOffset.add(currentOrigOffset + o)
                }
                builder.append(highlightedLine)
                currentTransformedOffset += lineLen

                if (lineIndex in foldedLineIndices) {
                    // Append fold placeholder " [...]"
                    val foldPlaceholder = " [...]"
                    builder.append(AnnotatedString(foldPlaceholder, SpanStyle(color = Color(0xFFBD93F9), fontWeight = FontWeight.Bold)))
                    currentTransformedOffset += foldPlaceholder.length
                    for (o in 0 until foldPlaceholder.length) {
                        transformedToOriginalOffset.add(currentOrigOffset + lineLen)
                    }
                }

                if (hasNewline) {
                    builder.append("\n")
                    originalToTransformedOffset[currentOrigOffset + lineLen] = currentTransformedOffset
                    transformedToOriginalOffset.add(currentOrigOffset + lineLen)
                    currentTransformedOffset += 1
                }
                currentOrigOffset += fullLineLen
            }
        }
        originalToTransformedOffset[originalCode.length] = currentTransformedOffset
        transformedToOriginalOffset.add(originalCode.length)

        val finalAnnotated = builder.toAnnotatedString()

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, originalCode.length)
                return originalToTransformedOffset[clamped].coerceIn(0, finalAnnotated.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, finalAnnotated.length)
                return if (clamped < transformedToOriginalOffset.size) {
                    transformedToOriginalOffset[clamped].coerceIn(0, originalCode.length)
                } else originalCode.length
            }
        }

        return TransformedText(text = finalAnnotated, offsetMapping = offsetMapping)
    }
}

fun highlightPythonSyntaxLine(lineStr: String): AnnotatedString {
    val builder = AnnotatedString.Builder()

    val keywordColor = Color(0xFFC678DD) // Purple
    val stringColor = Color(0xFF98C379)  // Green
    val commentColor = Color(0xFF7F848E) // Gray
    val numberColor = Color(0xFFD19A66)  // Orange
    val builtinColor = Color(0xFF61AFEF) // Blue
    val defaultColor = Color(0xFFABB2BF) // Light Gray

    val keywords = setOf(
        "def", "class", "if", "else", "elif", "for", "while", "in", "import",
        "from", "return", "True", "False", "None", "and", "or", "not", "break",
        "continue", "pass", "lambda", "try", "except", "finally", "raise", "with", "as", "is"
    )
    val builtins = setOf("print", "input", "range", "len", "int", "str", "float", "list", "sum", "type", "abs", "max", "min")

    var i = 0
    val n = lineStr.length

    while (i < n) {
        val c = lineStr[i]

        // Comment
        if (c == '#') {
            builder.append(AnnotatedString(lineStr.substring(i), SpanStyle(color = commentColor)))
            break
        }

        // Strings ("..." or '...')
        if (c == '"' || c == '\'') {
            val quote = c
            val start = i
            i++
            while (i < n && lineStr[i] != quote) {
                if (lineStr[i] == '\\' && i + 1 < n) i += 2 else i++
            }
            if (i < n && lineStr[i] == quote) i++
            builder.append(AnnotatedString(lineStr.substring(start, i), SpanStyle(color = stringColor)))
            continue
        }

        // Keywords and identifiers
        if (c.isLetter() || c == '_') {
            val start = i
            while (i < n && (lineStr[i].isLetterOrDigit() || lineStr[i] == '_')) i++
            val word = lineStr.substring(start, i)
            val color = when {
                word in keywords -> keywordColor
                word in builtins -> builtinColor
                else -> defaultColor
            }
            builder.append(AnnotatedString(word, SpanStyle(color = color)))
            continue
        }

        // Numbers
        if (c.isDigit()) {
            val start = i
            while (i < n && (lineStr[i].isDigit() || lineStr[i] == '.')) i++
            builder.append(AnnotatedString(lineStr.substring(start, i), SpanStyle(color = numberColor)))
            continue
        }

        builder.append(AnnotatedString(c.toString(), SpanStyle(color = defaultColor)))
        i++
    }

    return builder.toAnnotatedString()
}

/**
 * Draggable vertical splitter handle for resizing panes horizontally.
 */
@Composable
fun VerticalSplitterHandle(
    onDragPx: (deltaX: Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(8.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragPx(dragAmount.x)
                }
            }
            .background(Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF44475A))
        )
    }
}

/**
 * Draggable horizontal splitter handle for resizing stacked panes vertically.
 */
@Composable
fun HorizontalSplitterHandle(
    onDragPx: (deltaY: Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragPx(dragAmount.y)
                }
            }
            .background(Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(4.dp)
                .width(40.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF44475A))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    engine: CodeExecutionEngine
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val fileStorageManager = remember { FileStorageManager(context) }

    // Visibility Toggles
    var isExplorerVisible by remember { mutableStateOf(true) }
    var isConsoleVisible by remember { mutableStateOf(true) }

    // Layout Mode (Side-by-Side vs Stacked Top-Bottom)
    var layoutMode by remember { mutableStateOf(ConsoleLayoutMode.SIDE_BY_SIDE) }

    // Resizable Sizing States
    var explorerWidthDp by remember { mutableStateOf(220.dp) }
    var editorConsoleSplitRatio by remember { mutableFloatStateOf(0.55f) }

    // Opened Files Tabs List
    val openFilesList = remember { mutableStateListOf<File>() }
    var activeFile by remember { mutableStateOf<File?>(null) }

    var codeFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var isFileUnsaved by remember { mutableStateOf(false) }

    // Folded lines state
    val foldedLineIndices = remember { mutableStateListOf<Int>() }

    // Initialize default project & open initial sample file
    LaunchedEffect(Unit) {
        fileStorageManager.initializeDefaultProjectIfEmpty()
        val rootDir = fileStorageManager.getRootDirectory()
        val sampleDir = File(rootDir, "Sample Code")
        val defaultFile = File(sampleDir, "01_hello_world.py")
        val targetToOpen = if (defaultFile.exists()) defaultFile else {
            fileStorageManager.getProjectTree().children.firstOrNull { !it.isDirectory }?.let { File(it.absolutePath) }
        }

        if (targetToOpen != null && targetToOpen.exists()) {
            openFilesList.add(targetToOpen)
            activeFile = targetToOpen
            codeFieldValue = TextFieldValue(fileStorageManager.readFile(targetToOpen))
            isFileUnsaved = false
        }
    }

    fun saveActiveFile() {
        val currentFile = activeFile
        if (currentFile != null) {
            fileStorageManager.saveFile(currentFile, codeFieldValue.text)
            isFileUnsaved = false
        }
    }

    fun openFile(fileToOpen: File) {
        if (!fileToOpen.exists() || fileToOpen.isDirectory) return
        saveActiveFile()

        if (!openFilesList.contains(fileToOpen)) {
            openFilesList.add(fileToOpen)
        }
        activeFile = fileToOpen
        codeFieldValue = TextFieldValue(fileStorageManager.readFile(fileToOpen))
        isFileUnsaved = false
        foldedLineIndices.clear()
    }

    fun closeTab(fileToClose: File) {
        if (fileToClose == activeFile) {
            saveActiveFile()
            val index = openFilesList.indexOf(fileToClose)
            openFilesList.remove(fileToClose)
            if (openFilesList.isNotEmpty()) {
                val newActive = openFilesList.getOrNull(index.coerceAtMost(openFilesList.size - 1))
                if (newActive != null) {
                    openFile(newActive)
                } else {
                    activeFile = null
                    codeFieldValue = TextFieldValue("")
                }
            } else {
                activeFile = null
                codeFieldValue = TextFieldValue("")
            }
        } else {
            openFilesList.remove(fileToClose)
        }
    }

    var consoleOutput by remember { mutableStateOf("") }
    var consoleError by remember { mutableStateOf<String?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var executionTimeMs by remember { mutableStateOf<Long?>(null) }

    // Inline Console Input state (No popup dialog!)
    var isAwaitingInput by remember { mutableStateOf(false) }
    var consoleInputPrompt by remember { mutableStateOf("") }
    var consoleInputText by remember { mutableStateOf("") }
    var activeInputDeferred by remember { mutableStateOf<CompletableDeferred<String>?>(null) }

    // About & Privacy Info Dialog state
    var showAboutPrivacyDialog by remember { mutableStateOf(false) }

    // Selected Language
    var selectedLanguage by remember { mutableStateOf("Python 3") }
    var isLanguageDropdownExpanded by remember { mutableStateOf(false) }

    val currentLines = remember(codeFieldValue.text) { codeFieldValue.text.lines() }
    val foldRegions = remember(currentLines) { detectPythonFoldRegions(currentLines) }

    val syntaxTransformation = remember(foldedLineIndices.toSet(), foldRegions) {
        PythonSyntaxVisualTransformation(foldedLineIndices.toSet(), foldRegions)
    }

    fun submitConsoleInput() {
        val deferred = activeInputDeferred
        val typedText = consoleInputText
        if (deferred != null && isAwaitingInput) {
            isAwaitingInput = false
            consoleInputText = ""
            activeInputDeferred = null
            deferred.complete(typedText)
        }
    }

    fun runCode() {
        if (isRunning) return
        saveActiveFile()

        // Automatically show console when running code
        isConsoleVisible = true
        isRunning = true
        consoleOutput = "Running script...\n"
        consoleError = null
        executionTimeMs = null
        isAwaitingInput = false
        consoleInputText = ""

        coroutineScope.launch {
            val result: ExecutionResult = engine.execute(
                code = codeFieldValue.text,
                onInputRequired = { prompt ->
                    val deferred = CompletableDeferred<String>()
                    // Show console if hidden
                    isConsoleVisible = true
                    consoleInputPrompt = prompt
                    activeInputDeferred = deferred
                    isAwaitingInput = true

                    val response = deferred.await()
                    response
                }
            )
            consoleOutput = result.output
            consoleError = result.error
            executionTimeMs = result.executionTimeMs
            isRunning = false
            isAwaitingInput = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Toggle File Explorer Sidebar Icon Button
                        IconButton(
                            onClick = { isExplorerVisible = !isExplorerVisible }
                        ) {
                            Icon(
                                imageVector = if (isExplorerVisible) Icons.Default.FolderOpen else Icons.Default.Folder,
                                contentDescription = "Toggle Explorer",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Image(
                            painter = painterResource(id = R.drawable.ic_app_logo),
                            contentDescription = "KidCode Studio Logo",
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "KidCode Studio",
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                    }
                },
                actions = {
                    // Language Selector Dropdown
                    Box {
                        OutlinedButton(
                            onClick = { isLanguageDropdownExpanded = true },
                            modifier = Modifier.padding(end = 4.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = selectedLanguage, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null
                            )
                        }

                        DropdownMenu(
                            expanded = isLanguageDropdownExpanded,
                            onDismissRequest = { isLanguageDropdownExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Python 3", fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                            Text("Active", color = Color.White)
                                        }
                                    }
                                },
                                onClick = {
                                    selectedLanguage = "Python 3"
                                    isLanguageDropdownExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("JavaScript", color = Color.Gray)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Badge(containerColor = Color.Gray) {
                                            Text("Coming Soon", color = Color.White)
                                        }
                                    }
                                },
                                enabled = false,
                                onClick = {}
                            )
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("C++", color = Color.Gray)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Badge(containerColor = Color.Gray) {
                                            Text("Coming Soon", color = Color.White)
                                        }
                                    }
                                },
                                enabled = false,
                                onClick = {}
                            )
                        }
                    }

                    // SAVE Button
                    Button(
                        onClick = { saveActiveFile() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFileUnsaved) Color(0xFFFF9800) else Color(0xFF1E88E5),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Save File",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isFileUnsaved) "SAVE *" else "SAVED",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    // RUN CODE Button
                    Button(
                        onClick = { runCode() },
                        enabled = !isRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2E7D32),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Run", modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("RUN", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }

                    // Toggle Console Layout Mode (Side-by-Side vs Stacked)
                    IconButton(
                        onClick = {
                            layoutMode = if (layoutMode == ConsoleLayoutMode.SIDE_BY_SIDE) {
                                ConsoleLayoutMode.STACKED
                            } else {
                                ConsoleLayoutMode.SIDE_BY_SIDE
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (layoutMode == ConsoleLayoutMode.SIDE_BY_SIDE) Icons.Default.ViewAgenda else Icons.Default.VerticalSplit,
                            contentDescription = "Switch Console Layout Mode",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }

                    // Toggle Console Output Button
                    IconButton(
                        onClick = { isConsoleVisible = !isConsoleVisible }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "Toggle Console Output",
                            tint = if (isConsoleVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // CLEAR CONSOLE Button
                    IconButton(
                        onClick = {
                            consoleOutput = ""
                            consoleError = null
                            executionTimeMs = null
                            isAwaitingInput = false
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Clear Console",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // About & Privacy Shield Button
                    IconButton(
                        onClick = { showAboutPrivacyDialog = true }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "About & Privacy",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        // Main Landscape Resizable Workspace
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .padding(4.dp)
        ) {
            val totalWidthPx = this.constraints.maxWidth.toFloat()
            val totalHeightPx = this.constraints.maxHeight.toFloat()

            Row(modifier = Modifier.fillMaxSize()) {
                // Leftmost Pane: File Explorer Sidebar (Collapsible & Draggable Resizable)
                if (isExplorerVisible) {
                    FileExplorerView(
                        fileStorageManager = fileStorageManager,
                        activeFilePath = activeFile?.absolutePath,
                        onFileSelected = { selectedFile -> openFile(selectedFile) },
                        onTreeChanged = { /* tree updated */ },
                        modifier = Modifier.width(explorerWidthDp)
                    )

                    // Draggable Vertical Splitter between Explorer and Workspace
                    VerticalSplitterHandle(
                        onDragPx = { deltaX ->
                            val deltaDp = with(density) { deltaX.toDp() }
                            explorerWidthDp = (explorerWidthDp + deltaDp).coerceIn(140.dp, 380.dp)
                        }
                    )
                }

                // Workspace Container (Code Editor + Console Output)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    if (!isConsoleVisible) {
                        // Only Code Editor displayed full size
                        CodeEditorCard(
                            openFilesList = openFilesList,
                            activeFile = activeFile,
                            isFileUnsaved = isFileUnsaved,
                            codeFieldValue = codeFieldValue,
                            syntaxTransformation = syntaxTransformation,
                            foldRegions = foldRegions,
                            foldedLineIndices = foldedLineIndices,
                            onToggleFold = { lineIdx ->
                                if (foldedLineIndices.contains(lineIdx)) {
                                    foldedLineIndices.remove(lineIdx)
                                } else {
                                    foldedLineIndices.add(lineIdx)
                                }
                            },
                            onFileSelect = { openFile(it) },
                            onCloseTab = { closeTab(it) },
                            onCodeChange = {
                                codeFieldValue = it
                                isFileUnsaved = true
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (layoutMode == ConsoleLayoutMode.SIDE_BY_SIDE) {
                        // Side-by-Side Mode (Vertical Split)
                        Row(modifier = Modifier.fillMaxSize()) {
                            CodeEditorCard(
                                openFilesList = openFilesList,
                                activeFile = activeFile,
                                isFileUnsaved = isFileUnsaved,
                                codeFieldValue = codeFieldValue,
                                syntaxTransformation = syntaxTransformation,
                                foldRegions = foldRegions,
                                foldedLineIndices = foldedLineIndices,
                                onToggleFold = { lineIdx ->
                                    if (foldedLineIndices.contains(lineIdx)) {
                                        foldedLineIndices.remove(lineIdx)
                                    } else {
                                        foldedLineIndices.add(lineIdx)
                                    }
                                },
                                onFileSelect = { openFile(it) },
                                onCloseTab = { closeTab(it) },
                                onCodeChange = {
                                    codeFieldValue = it
                                    isFileUnsaved = true
                                },
                                modifier = Modifier
                                    .weight(editorConsoleSplitRatio)
                                    .fillMaxHeight()
                            )

                            // Draggable Vertical Splitter between Editor and Console
                            VerticalSplitterHandle(
                                onDragPx = { deltaX ->
                                    val remainingWidthPx = totalWidthPx - with(density) { (if (isExplorerVisible) explorerWidthDp else 0.dp).toPx() }
                                    if (remainingWidthPx > 0) {
                                        val deltaRatio = deltaX / remainingWidthPx
                                        editorConsoleSplitRatio = (editorConsoleSplitRatio + deltaRatio).coerceIn(0.20f, 0.85f)
                                    }
                                }
                            )

                            ConsoleOutputCard(
                                isRunning = isRunning,
                                isAwaitingInput = isAwaitingInput,
                                consoleOutput = consoleOutput,
                                consoleError = consoleError,
                                executionTimeMs = executionTimeMs,
                                consoleInputPrompt = consoleInputPrompt,
                                consoleInputText = consoleInputText,
                                onConsoleInputTextChange = { consoleInputText = it },
                                onSubmitInput = { submitConsoleInput() },
                                onCloseConsole = { isConsoleVisible = false },
                                modifier = Modifier
                                    .weight(1f - editorConsoleSplitRatio)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        // Stacked Mode (Horizontal Split / Top-Bottom)
                        Column(modifier = Modifier.fillMaxSize()) {
                            CodeEditorCard(
                                openFilesList = openFilesList,
                                activeFile = activeFile,
                                isFileUnsaved = isFileUnsaved,
                                codeFieldValue = codeFieldValue,
                                syntaxTransformation = syntaxTransformation,
                                foldRegions = foldRegions,
                                foldedLineIndices = foldedLineIndices,
                                onToggleFold = { lineIdx ->
                                    if (foldedLineIndices.contains(lineIdx)) {
                                        foldedLineIndices.remove(lineIdx)
                                    } else {
                                        foldedLineIndices.add(lineIdx)
                                    }
                                },
                                onFileSelect = { openFile(it) },
                                onCloseTab = { closeTab(it) },
                                onCodeChange = {
                                    codeFieldValue = it
                                    isFileUnsaved = true
                                },
                                modifier = Modifier
                                    .weight(editorConsoleSplitRatio)
                                    .fillMaxWidth()
                            )

                            // Draggable Horizontal Splitter between Top Editor and Bottom Console
                            HorizontalSplitterHandle(
                                onDragPx = { deltaY ->
                                    if (totalHeightPx > 0) {
                                        val deltaRatio = deltaY / totalHeightPx
                                        editorConsoleSplitRatio = (editorConsoleSplitRatio + deltaRatio).coerceIn(0.20f, 0.85f)
                                    }
                                }
                            )

                            ConsoleOutputCard(
                                isRunning = isRunning,
                                isAwaitingInput = isAwaitingInput,
                                consoleOutput = consoleOutput,
                                consoleError = consoleError,
                                executionTimeMs = executionTimeMs,
                                consoleInputPrompt = consoleInputPrompt,
                                consoleInputText = consoleInputText,
                                onConsoleInputTextChange = { consoleInputText = it },
                                onSubmitInput = { submitConsoleInput() },
                                onCloseConsole = { isConsoleVisible = false },
                                modifier = Modifier
                                    .weight(1f - editorConsoleSplitRatio)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    // About & Privacy Dialog Popup
    if (showAboutPrivacyDialog) {
        AboutPrivacyDialog(
            onDismissRequest = { showAboutPrivacyDialog = false }
        )
    }
}

/**
 * Reusable Code Editor Card with IDE tabs, quick symbol bar, line numbers, code folding, syntax highlighting, and 2D overflow scrolling.
 */
@Composable
fun CodeEditorCard(
    openFilesList: List<File>,
    activeFile: File?,
    isFileUnsaved: Boolean,
    codeFieldValue: TextFieldValue,
    syntaxTransformation: VisualTransformation,
    foldRegions: Map<Int, Int>,
    foldedLineIndices: List<Int>,
    onToggleFold: (Int) -> Unit,
    onFileSelect: (File) -> Unit,
    onCloseTab: (File) -> Unit,
    onCodeChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF21222C))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // IDE File Tabs Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(Color(0xFF191A21))
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (openFilesList.isEmpty()) {
                    Text(
                        text = "No open files",
                        color = Color(0xFF6272A4),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                } else {
                    openFilesList.forEach { fileItem ->
                        val isCurrentActive = activeFile == fileItem
                        Surface(
                            color = if (isCurrentActive) Color(0xFF21222C) else Color(0xFF141419),
                            modifier = Modifier
                                .fillMaxHeight()
                                .clickable { onFileSelect(fileItem) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    tint = if (isCurrentActive) Color(0xFF50FA7B) else Color(0xFF6272A4),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = fileItem.name + if (isCurrentActive && isFileUnsaved) " *" else "",
                                    color = if (isCurrentActive) Color(0xFFF8F8F2) else Color(0xFF6272A4),
                                    fontWeight = if (isCurrentActive) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = { onCloseTab(fileItem) },
                                    modifier = Modifier.size(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close tab",
                                        tint = Color(0xFF6272A4),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(Color(0xFF282A36))
                        )
                    }
                }
            }

            // Dynamic Symbol Shortcut Bar above keyboard
            val shortcutSymbols = listOf(":", ";", "{", "}", "(", ")", "\"", "'", "=", "Tab")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF282A36))
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                shortcutSymbols.forEach { sym ->
                    Surface(
                        onClick = {
                            val insertion = if (sym == "Tab") "    " else sym
                            val currentText = codeFieldValue.text
                            val selStart = codeFieldValue.selection.start
                            val selEnd = codeFieldValue.selection.end
                            val newText = currentText.substring(0, selStart) + insertion + currentText.substring(selEnd)
                            val newCursorPos = selStart + insertion.length
                            onCodeChange(
                                TextFieldValue(
                                    text = newText,
                                    selection = TextRange(newCursorPos)
                                )
                            )
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF44475A)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sym,
                                color = Color(0xFFF8F8F2),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Code Editor + Line Numbers & Folding Gutter (2D Scrollable)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                val lines = codeFieldValue.text.lines()
                val linesCount = lines.size.coerceAtLeast(1)

                val verticalScrollState = rememberScrollState()
                val horizontalScrollState = rememberScrollState()

                // Hidden lines set based on active folds
                val hiddenLines = remember(foldedLineIndices.toList(), foldRegions) {
                    val hiddenSet = mutableSetOf<Int>()
                    for (start in foldedLineIndices) {
                        val end = foldRegions[start]
                        if (end != null) {
                            for (k in (start + 1)..end) {
                                hiddenSet.add(k)
                            }
                        }
                    }
                    hiddenSet
                }

                // Line Numbers + Fold Carets Gutter Column (Synchronized Vertical Scroll)
                Column(
                    modifier = Modifier
                        .width(48.dp)
                        .padding(end = 6.dp)
                        .verticalScroll(verticalScrollState),
                    horizontalAlignment = Alignment.End
                ) {
                    for (lineIdx in 0 until linesCount) {
                        if (lineIdx in hiddenLines) continue

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.height(26.dp)
                        ) {
                            // Fold Caret Button
                            if (lineIdx in foldRegions) {
                                val isFolded = foldedLineIndices.contains(lineIdx)
                                Icon(
                                    imageVector = if (isFolded) Icons.Default.KeyboardArrowRight else Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Toggle Fold",
                                    tint = Color(0xFFBD93F9),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onToggleFold(lineIdx) }
                                )
                            } else {
                                Spacer(modifier = Modifier.width(16.dp))
                            }

                            Spacer(modifier = Modifier.width(2.dp))

                            Text(
                                text = "${lineIdx + 1}",
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 18.sp,
                                    color = Color(0xFF6272A4),
                                    textAlign = TextAlign.End
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(Color(0xFF44475A))
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Text Field Editor (2D Overflow Scroll: Both Vertical & Horizontal Scroll)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalScrollState)
                        .verticalScroll(verticalScrollState)
                ) {
                    BasicTextField(
                        value = codeFieldValue,
                        onValueChange = { updatedValue ->
                            val autoIndented = calculateAutoIndentedText(codeFieldValue, updatedValue)
                            onCodeChange(autoIndented)
                        },
                        modifier = Modifier.defaultMinSize(minWidth = 1000.dp, minHeight = 400.dp),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            color = Color(0xFFF8F8F2),
                            lineHeight = 26.sp
                        ),
                        cursorBrush = SolidColor(Color(0xFFFF79C6)),
                        visualTransformation = syntaxTransformation
                    )
                }
            }
        }
    }
}

/**
 * Reusable Console Output Card displaying execution logs, status, 2D scrolling, and inline terminal input bar.
 */
@Composable
fun ConsoleOutputCard(
    isRunning: Boolean,
    isAwaitingInput: Boolean,
    consoleOutput: String,
    consoleError: String?,
    executionTimeMs: Long?,
    consoleInputPrompt: String,
    consoleInputText: String,
    onConsoleInputTextChange: (String) -> Unit,
    onSubmitInput: () -> Unit,
    onCloseConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF181825))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Console Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF11111B))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = Color(0xFF89B4FA),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CONSOLE OUTPUT",
                        color = Color(0xFFCDD6F4),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Execution Status Badge with Official Material Icons
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isAwaitingInput -> Color(0xFFFAB387).copy(alpha = 0.25f)
                            isRunning -> Color(0xFFF9E2AF).copy(alpha = 0.2f)
                            consoleError != null -> Color(0xFFF38BA8).copy(alpha = 0.2f)
                            executionTimeMs != null -> Color(0xFFA6E3A1).copy(alpha = 0.2f)
                            else -> Color.Transparent
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            when {
                                isAwaitingInput -> {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = Color(0xFFFAB387),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Input Required",
                                        color = Color(0xFFFAB387),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                isRunning -> {
                                    CircularProgressIndicator(
                                        color = Color(0xFFF9E2AF),
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Running...",
                                        color = Color(0xFFF9E2AF),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                consoleError != null -> {
                                    Icon(
                                        imageVector = Icons.Default.Error,
                                        contentDescription = null,
                                        tint = Color(0xFFF38BA8),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Error",
                                        color = Color(0xFFF38BA8),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                executionTimeMs != null -> {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFFA6E3A1),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Done in ${executionTimeMs}ms",
                                        color = Color(0xFFA6E3A1),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "Idle",
                                        color = Color(0xFF6C7086),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Hide Console Button
                    IconButton(
                        onClick = onCloseConsole,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hide Console",
                            tint = Color(0xFF6C7086),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Console Body + Log Output
            val consoleVerticalScrollState = rememberScrollState()
            val consoleHorizontalScrollState = rememberScrollState()

            // Auto-scroll to bottom when new logs or errors arrive
            LaunchedEffect(consoleOutput, consoleError) {
                if (consoleOutput.isNotEmpty() || consoleError != null) {
                    consoleVerticalScrollState.animateScrollTo(consoleVerticalScrollState.maxValue)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(consoleVerticalScrollState)
                        .horizontalScroll(consoleHorizontalScrollState)
                ) {
                    if (consoleOutput.isNotBlank()) {
                        Text(
                            text = consoleOutput,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 15.sp,
                                color = Color(0xFFA6E3A1)
                            )
                        )
                    }

                    if (consoleError != null) {
                        if (consoleOutput.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF313244),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = consoleError,
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp,
                                    color = Color(0xFFF38BA8)
                                ),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (consoleOutput.isBlank() && consoleError == null && !isRunning) {
                        Text(
                            text = "Press 'RUN' to execute your Python script!\nOutput and errors will appear here.",
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                color = Color(0xFF6C7086)
                            )
                        )
                    }
                }
            }

            // INLINE CONSOLE INPUT BAR (NO POPUP DIALOG!)
            if (isAwaitingInput) {
                Surface(
                    color = Color(0xFF313244),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color(0xFFFAB387),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        BasicTextField(
                            value = consoleInputText,
                            onValueChange = onConsoleInputTextChange,
                            modifier = Modifier.weight(1f),
                            textStyle = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 16.sp,
                                color = Color(0xFFF8F8F2)
                            ),
                            cursorBrush = SolidColor(Color(0xFFFAB387)),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSubmitInput() }),
                            decorationBox = { innerTextField ->
                                Box {
                                    if (consoleInputText.isEmpty()) {
                                        Text(
                                            text = if (consoleInputPrompt.isNotBlank()) consoleInputPrompt else "Enter response here...",
                                            style = TextStyle(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 15.sp,
                                                color = Color(0xFF6C7086)
                                            )
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = onSubmitInput,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFAB387),
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("SEND", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
