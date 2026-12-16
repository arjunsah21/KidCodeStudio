package com.paliganj.kidcodestudio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paliganj.kidcodestudio.storage.FileStorageManager
import com.paliganj.kidcodestudio.storage.ProjectItem
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileExplorerView(
    fileStorageManager: FileStorageManager,
    activeFilePath: String?,
    onFileSelected: (File) -> Unit,
    onTreeChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    var rootTree by remember { mutableStateOf(fileStorageManager.getProjectTree()) }
    val rootDirectory = remember { fileStorageManager.getRootDirectory() }
    var selectedTargetDirectory by remember { mutableStateOf(rootDirectory) }

    // Drag and Drop States (VS Code style)
    var draggedFile by remember { mutableStateOf<File?>(null) }
    var dropTargetFolder by remember { mutableStateOf<File?>(null) }
    var isRootDropTarget by remember { mutableStateOf(false) }

    // Dialog States
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var itemToRename by remember { mutableStateOf<File?>(null) }
    var itemToDelete by remember { mutableStateOf<File?>(null) }
    var itemToMove by remember { mutableStateOf<File?>(null) }

    var newFileNameInput by remember { mutableStateOf("") }
    var newFolderNameInput by remember { mutableStateOf("") }
    var renameInput by remember { mutableStateOf("") }

    fun refreshTree() {
        rootTree = fileStorageManager.getProjectTree()
        onTreeChanged()
    }

    Card(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF191A21))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // File Explorer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF21222C))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = Color(0xFF8BE9FD),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "EXPLORER",
                        color = Color(0xFFF8F8F2),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Row {
                    IconButton(
                        onClick = {
                            newFileNameInput = ""
                            showCreateFileDialog = true
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NoteAdd,
                            contentDescription = "New File",
                            tint = Color(0xFF50FA7B),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            newFolderNameInput = ""
                            showCreateFolderDialog = true
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = "New Folder",
                            tint = Color(0xFFFFB86C),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { refreshTree() },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = Color(0xFFBD93F9),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Target Folder Banner & Root Drop Target
            Surface(
                color = when {
                    isRootDropTarget -> Color(0xFFBD93F9).copy(alpha = 0.35f)
                    selectedTargetDirectory.absolutePath == rootDirectory.absolutePath -> Color(0xFF44475A)
                    else -> Color(0xFF282A36)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedTargetDirectory = rootDirectory }
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {},
                            onDragEnd = {
                                val source = draggedFile
                                if (source != null) {
                                    fileStorageManager.moveItem(source, rootDirectory)
                                    refreshTree()
                                }
                                draggedFile = null
                                dropTargetFolder = null
                                isRootDropTarget = false
                            },
                            onDragCancel = {
                                draggedFile = null
                                dropTargetFolder = null
                                isRootDropTarget = false
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (draggedFile != null) {
                                    isRootDropTarget = true
                                    dropTargetFolder = rootDirectory
                                }
                            }
                        )
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isRootDropTarget) "Drop here for Root" else "Target: ",
                            color = if (isRootDropTarget) Color(0xFF50FA7B) else Color(0xFF6272A4),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (!isRootDropTarget) {
                            Text(
                                text = if (selectedTargetDirectory.absolutePath == rootDirectory.absolutePath) "Root Folder" else selectedTargetDirectory.name,
                                color = Color(0xFFBD93F9),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Reset target to Root button
                    if (selectedTargetDirectory.absolutePath != rootDirectory.absolutePath) {
                        Surface(
                            onClick = { selectedTargetDirectory = rootDirectory },
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFF44475A)
                        ) {
                            Text(
                                text = "Root",
                                color = Color(0xFFF8F8F2),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Drag & Drop Active Notice Banner
            if (draggedFile != null) {
                Surface(
                    color = Color(0xFFBD93F9).copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DriveFileMove,
                            contentDescription = null,
                            tint = Color(0xFFBD93F9),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Moving '${draggedFile?.name}' -> Drop on folder",
                            color = Color(0xFFF8F8F2),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // File Tree Content Column (Vertical Scrollable)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                rootTree.children.forEach { child ->
                    ProjectItemRow(
                        item = child,
                        depth = 0,
                        activeFilePath = activeFilePath,
                        selectedTargetDirPath = selectedTargetDirectory.absolutePath,
                        draggedFile = draggedFile,
                        dropTargetFolder = dropTargetFolder,
                        onDragStart = { file ->
                            draggedFile = file
                            isRootDropTarget = false
                        },
                        onDragHoverFolder = { folder ->
                            dropTargetFolder = folder
                            isRootDropTarget = false
                        },
                        onDragEnd = {
                            val source = draggedFile
                            val target = dropTargetFolder
                            if (source != null && target != null && target.isDirectory) {
                                fileStorageManager.moveItem(source, target)
                                refreshTree()
                            }
                            draggedFile = null
                            dropTargetFolder = null
                            isRootDropTarget = false
                        },
                        onFileClick = { file -> onFileSelected(file) },
                        onFolderSelect = { dir -> selectedTargetDirectory = dir },
                        onNewFileInFolder = { dir ->
                            selectedTargetDirectory = dir
                            newFileNameInput = ""
                            showCreateFileDialog = true
                        },
                        onNewFolderInFolder = { dir ->
                            selectedTargetDirectory = dir
                            newFolderNameInput = ""
                            showCreateFolderDialog = true
                        },
                        onMoveClick = { file -> itemToMove = file },
                        onRenameClick = { file ->
                            itemToRename = file
                            renameInput = file.name
                        },
                        onDeleteClick = { file -> itemToDelete = file }
                    )
                }
            }
        }
    }

    // Dialog: Create New File (With Root & Subfolder Picker)
    if (showCreateFileDialog) {
        val availableFolders = remember { fileStorageManager.getAllDirectories() }

        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            title = { Text("New File", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Destination Folder:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    var dropdownExpanded by remember { mutableStateOf(false) }

                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = Color(0xFFFFB86C))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedTargetDirectory.absolutePath == rootDirectory.absolutePath) "📁 Root Directory" else selectedTargetDirectory.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            availableFolders.forEach { folder ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (folder.absolutePath == rootDirectory.absolutePath) "📁 Root Directory" else "📁 ${folder.name}",
                                            fontWeight = if (folder.absolutePath == rootDirectory.absolutePath) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, tint = Color(0xFFFFB86C)) },
                                    onClick = {
                                        selectedTargetDirectory = folder
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newFileNameInput,
                        onValueChange = { newFileNameInput = it },
                        label = { Text("File Name (e.g. script.py)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFileNameInput.isNotBlank()) {
                            val newFile = fileStorageManager.createNewFile(selectedTargetDirectory, newFileNameInput.trim())
                            showCreateFileDialog = false
                            refreshTree()
                            onFileSelected(newFile)
                        }
                    }
                ) {
                    Text("Create File")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showCreateFileDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Create New Folder (With Root & Parent Directory Picker)
    if (showCreateFolderDialog) {
        val availableFolders = remember { fileStorageManager.getAllDirectories() }

        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("New Folder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Parent Directory:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    var dropdownExpanded by remember { mutableStateOf(false) }

                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = Color(0xFFFFB86C))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedTargetDirectory.absolutePath == rootDirectory.absolutePath) "📁 Root Directory" else selectedTargetDirectory.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            availableFolders.forEach { folder ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (folder.absolutePath == rootDirectory.absolutePath) "📁 Root Directory" else "📁 ${folder.name}",
                                            fontWeight = if (folder.absolutePath == rootDirectory.absolutePath) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, tint = Color(0xFFFFB86C)) },
                                    onClick = {
                                        selectedTargetDirectory = folder
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newFolderNameInput,
                        onValueChange = { newFolderNameInput = it },
                        label = { Text("Folder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFolderNameInput.isNotBlank()) {
                            fileStorageManager.createNewFolder(selectedTargetDirectory, newFolderNameInput.trim())
                            showCreateFolderDialog = false
                            refreshTree()
                        }
                    }
                ) {
                    Text("Create Folder")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Move Item To Folder (Including Root Level option)
    if (itemToMove != null) {
        val availableFolders = remember { fileStorageManager.getAllDirectories() }
        var targetMoveFolder by remember { mutableStateOf(availableFolders.firstOrNull() ?: rootDirectory) }

        AlertDialog(
            onDismissRequest = { itemToMove = null },
            title = { Text("Move '${itemToMove?.name}'", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Select Destination Folder:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    var dropdownExpanded by remember { mutableStateOf(false) }

                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = Color(0xFFFFB86C))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (targetMoveFolder.absolutePath == rootDirectory.absolutePath) "📁 Root Directory" else targetMoveFolder.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            availableFolders.forEach { folder ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (folder.absolutePath == rootDirectory.absolutePath) "📁 Root Directory" else "📁 ${folder.name}",
                                            fontWeight = if (folder.absolutePath == rootDirectory.absolutePath) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, tint = Color(0xFFFFB86C)) },
                                    onClick = {
                                        targetMoveFolder = folder
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val source = itemToMove
                        if (source != null) {
                            val moved = fileStorageManager.moveItem(source, targetMoveFolder)
                            itemToMove = null
                            refreshTree()
                            if (moved != null && !moved.isDirectory) {
                                onFileSelected(moved)
                            }
                        }
                    }
                ) {
                    Text("Move")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { itemToMove = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Rename Item
    if (itemToRename != null) {
        AlertDialog(
            onDismissRequest = { itemToRename = null },
            title = { Text("Rename", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = itemToRename
                        if (target != null && renameInput.isNotBlank()) {
                            val renamed = fileStorageManager.renameItem(target, renameInput.trim())
                            itemToRename = null
                            refreshTree()
                            if (renamed != null && !renamed.isDirectory) {
                                onFileSelected(renamed)
                            }
                        }
                    }
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { itemToRename = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Delete Confirmation
    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Delete Item?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to delete '${itemToDelete?.name}'? This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = itemToDelete
                        if (target != null) {
                            fileStorageManager.deleteItem(target)
                            itemToDelete = null
                            refreshTree()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { itemToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ProjectItemRow(
    item: ProjectItem,
    depth: Int,
    activeFilePath: String?,
    selectedTargetDirPath: String?,
    draggedFile: File?,
    dropTargetFolder: File?,
    onDragStart: (File) -> Unit,
    onDragHoverFolder: (File) -> Unit,
    onDragEnd: () -> Unit,
    onFileClick: (File) -> Unit,
    onFolderSelect: (File) -> Unit,
    onNewFileInFolder: (File) -> Unit,
    onNewFolderInFolder: (File) -> Unit,
    onMoveClick: (File) -> Unit,
    onRenameClick: (File) -> Unit,
    onDeleteClick: (File) -> Unit
) {
    var isExpanded by remember { mutableStateOf(true) }
    var isMenuExpanded by remember { mutableStateOf(false) }

    val fileObj = remember(item.absolutePath) { File(item.absolutePath) }
    val isSelected = activeFilePath == item.absolutePath
    val isTargetFolder = selectedTargetDirPath == item.absolutePath
    val isDropTarget = dropTargetFolder?.absolutePath == item.absolutePath && item.isDirectory
    val isBeingDragged = draggedFile?.absolutePath == item.absolutePath

    Column {
        Surface(
            color = when {
                isDropTarget -> Color(0xFFBD93F9).copy(alpha = 0.35f)
                isSelected -> Color(0xFF44475A)
                isTargetFolder && item.isDirectory -> Color(0xFF282A36)
                else -> Color.Transparent
            },
            border = if (isDropTarget) BorderStroke(1.5.dp, Color(0xFFBD93F9)) else null,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 1.dp)
                .pointerInput(item.absolutePath) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            onDragStart(fileObj)
                        },
                        onDragEnd = {
                            onDragEnd()
                        },
                        onDragCancel = {
                            onDragEnd()
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            if (item.isDirectory && fileObj != draggedFile) {
                                onDragHoverFolder(fileObj)
                            }
                        }
                    )
                }
                .clickable {
                    if (draggedFile != null && item.isDirectory) {
                        onDragHoverFolder(fileObj)
                        onDragEnd()
                    } else if (item.isDirectory) {
                        isExpanded = !isExpanded
                        onFolderSelect(fileObj)
                    } else {
                        onFileClick(fileObj)
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (depth * 12).dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Item Name + Icon Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (item.isDirectory) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color(0xFF6272A4),
                            modifier = Modifier.size(16.dp)
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                            contentDescription = null,
                            tint = Color(0xFFFFB86C),
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.width(14.dp))
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = if (isBeingDragged) Color(0xFFBD93F9) else Color(0xFF50FA7B),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = item.name,
                        color = when {
                            isBeingDragged -> Color(0xFFBD93F9)
                            isSelected -> Color(0xFF50FA7B)
                            else -> Color(0xFFF8F8F2)
                        },
                        fontSize = 13.sp,
                        fontWeight = if (isSelected || isTargetFolder || isDropTarget) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Options Menu Button
                Box {
                    IconButton(
                        onClick = { isMenuExpanded = true },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Options",
                            tint = Color(0xFF6272A4),
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = isMenuExpanded,
                        onDismissRequest = { isMenuExpanded = false }
                    ) {
                        if (item.isDirectory) {
                            DropdownMenuItem(
                                text = { Text("New File Here") },
                                leadingIcon = { Icon(Icons.Default.NoteAdd, contentDescription = null, tint = Color(0xFF50FA7B)) },
                                onClick = {
                                    isMenuExpanded = false
                                    onNewFileInFolder(fileObj)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New Folder Here") },
                                leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = Color(0xFFFFB86C)) },
                                onClick = {
                                    isMenuExpanded = false
                                    onNewFolderInFolder(fileObj)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Move To Folder...") },
                            leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null, tint = Color(0xFF8BE9FD)) },
                            onClick = {
                                isMenuExpanded = false
                                onMoveClick(fileObj)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                isMenuExpanded = false
                                onRenameClick(fileObj)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                isMenuExpanded = false
                                onDeleteClick(fileObj)
                            }
                        )
                    }
                }
            }
        }

        if (item.isDirectory && isExpanded) {
            item.children.forEach { child ->
                ProjectItemRow(
                    item = child,
                    depth = depth + 1,
                    activeFilePath = activeFilePath,
                    selectedTargetDirPath = selectedTargetDirPath,
                    draggedFile = draggedFile,
                    dropTargetFolder = dropTargetFolder,
                    onDragStart = onDragStart,
                    onDragHoverFolder = onDragHoverFolder,
                    onDragEnd = onDragEnd,
                    onFileClick = onFileClick,
                    onFolderSelect = onFolderSelect,
                    onNewFileInFolder = onNewFileInFolder,
                    onNewFolderInFolder = onNewFolderInFolder,
                    onMoveClick = onMoveClick,
                    onRenameClick = onRenameClick,
                    onDeleteClick = onDeleteClick
                )
            }
        }
    }
}
