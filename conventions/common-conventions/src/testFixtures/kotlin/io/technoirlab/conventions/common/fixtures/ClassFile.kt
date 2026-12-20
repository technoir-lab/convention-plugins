package io.technoirlab.conventions.common.fixtures

import java.io.DataInputStream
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
