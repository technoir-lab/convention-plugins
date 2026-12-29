package io.technoirlab.conventions.common.fixtures

import java.io.DataInputStream
import java.nio.file.FileSystem
import java.nio.file.FileSystems
import java.nio.file.Path
import kotlin.io.path.inputStream

private const val CLASS_FILE_MAGIC = 0xCAFEBABE.toInt()
private const val JAVA_1_MAJOR_VERSION_OFFSET = 44

/**
 * Returns the Java release that this class file targets, such as `25` for class file major version 69.
 */
fun Path.classFileJavaVersion(): Int = DataInputStream(inputStream().buffered()).use { input ->
    check(input.readInt() == CLASS_FILE_MAGIC) { "$this is not a class file" }
    input.readUnsignedShort()
    input.readUnsignedShort() - JAVA_1_MAJOR_VERSION_OFFSET
}

/**
 * Returns the Java release that a class in this JAR targets.
 */
fun Path.jarClassJavaVersion(className: String): Int = FileSystems.newFileSystem(this).use { it.classJavaVersion(className) }

/**
 * Returns the Java release that a class in this AAR targets.
 */
fun Path.aarClassJavaVersion(className: String): Int = FileSystems.newFileSystem(this).use { aar ->
    aar.getPath("classes.jar").jarClassJavaVersion(className)
}

private fun FileSystem.classJavaVersion(className: String): Int = getPath("${className.replace('.', '/')}.class").classFileJavaVersion()
