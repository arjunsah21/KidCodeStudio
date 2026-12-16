package com.paliganj.kidcodestudio.storage

import android.content.Context
import java.io.File

/**
 * Data model for files and directories in the IDE workspace.
 */
data class ProjectItem(
    val name: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val children: List<ProjectItem> = emptyList()
)

/**
 * Manager class for file operations: reading, saving, creating files & folders, renaming, deleting, and moving items.
 */
class FileStorageManager(private val context: Context) {

    private val rootProjectsDir: File
        get() {
            val dir = File(context.filesDir, "projects")
            if (!dir.exists()) {
                dir.mkdirs()
            }
            return dir
        }

    fun initializeDefaultProjectIfEmpty() {
        val root = rootProjectsDir
        val files = root.listFiles()
        if (files.isNullOrEmpty()) {
            val sampleCodeFolder = File(root, "Sample Code")
            sampleCodeFolder.mkdirs()

            createFile(
                sampleCodeFolder,
                "01_hello_world.py",
                """# Hello World in Python!
print("Hello, KidCode Studio!")
name = input("What is your name? ")
print("Nice to meet you, " + name + "!")
"""
            )

            createFile(
                sampleCodeFolder,
                "02_star_pattern.py",
                """# 7x7 Star Pattern Loop
print("--- 7x7 Star Pyramid ---")
for i in range(1, 8):
    print("* " * i)

print("\n--- 7x7 Star Square ---")
for row in range(7):
    print("# " * 7)
"""
            )

            createFile(
                sampleCodeFolder,
                "03_simple_calculator.py",
                """# Simple Calculator
print("=== Fun Calculator ===")
num1 = int(input("Enter first number: "))
num2 = int(input("Enter second number: "))

print(f"Sum: {num1} + {num2} = {num1 + num2}")
print(f"Product: {num1} * {num2} = {num1 * num2}")
"""
            )

            createFile(
                sampleCodeFolder,
                "04_number_guessing.py",
                """# Number Guessing Game
secret_number = 7
print("I am thinking of a number between 1 and 10...")
guess = int(input("Take a guess: "))

if guess == secret_number:
    print("Congratulations! You guessed it right!")
elif guess < secret_number:
    print("Too low! The secret number was", secret_number)
else:
    print("Too high! The secret number was", secret_number)
"""
            )

            val myProjectsFolder = File(root, "My Projects")
            myProjectsFolder.mkdirs()

            createFile(
                myProjectsFolder,
                "main.py",
                """# Write your Python code here!
print("Welcome to KidCode Studio!")
"""
            )
        }
    }

    fun getProjectTree(): ProjectItem {
        initializeDefaultProjectIfEmpty()
        return buildNode(rootProjectsDir)
    }

    private fun buildNode(file: File): ProjectItem {
        if (file.isDirectory) {
            val childrenFiles = file.listFiles()?.sortedWith(
                compareBy({ !it.isDirectory }, { it.name.lowercase() })
            ) ?: emptyList()

            val children = childrenFiles.map { buildNode(it) }
            return ProjectItem(
                name = file.name,
                absolutePath = file.absolutePath,
                isDirectory = true,
                children = children
            )
        } else {
            return ProjectItem(
                name = file.name,
                absolutePath = file.absolutePath,
                isDirectory = false
            )
        }
    }

    fun readFile(file: File): String {
        return if (file.exists() && file.isFile) {
            file.readText()
        } else ""
    }

    fun saveFile(file: File, content: String) {
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    fun createNewFile(parentDir: File, fileName: String): File {
        val nameWithExt = if (!fileName.endsWith(".py") && !fileName.contains(".")) {
            "$fileName.py"
        } else fileName
        val target = File(parentDir, nameWithExt)
        target.parentFile?.mkdirs()
        if (!target.exists()) {
            target.createNewFile()
        }
        return target
    }

    fun createNewFolder(parentDir: File, folderName: String): File {
        val target = File(parentDir, folderName)
        if (!target.exists()) {
            target.mkdirs()
        }
        return target
    }

    fun deleteItem(file: File): Boolean {
        return if (file.isDirectory) {
            file.deleteRecursively()
        } else {
            file.delete()
        }
    }

    fun renameItem(file: File, newName: String): File? {
        val dest = File(file.parentFile, newName)
        return if (file.renameTo(dest)) dest else null
    }

    fun moveItem(source: File, targetDir: File): File? {
        if (!source.exists() || !targetDir.isDirectory) return null
        val dest = File(targetDir, source.name)
        if (dest.absolutePath == source.absolutePath) return source
        return if (source.renameTo(dest)) dest else null
    }

    fun getAllDirectories(startDir: File = rootProjectsDir): List<File> {
        val result = mutableListOf<File>()
        result.add(startDir)
        startDir.listFiles()?.filter { it.isDirectory }?.forEach { subDir ->
            result.addAll(getAllDirectories(subDir))
        }
        return result
    }

    private fun createFile(parent: File, name: String, content: String) {
        val f = File(parent, name)
        f.writeText(content)
    }

    fun getRootDirectory(): File = rootProjectsDir
}
