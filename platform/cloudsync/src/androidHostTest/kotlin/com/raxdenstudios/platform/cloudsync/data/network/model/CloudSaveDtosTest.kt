package com.raxdenstudios.platform.cloudsync.data.network.model

import com.google.gson.annotations.Expose
import com.google.gson.annotations.SerializedName
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/**
 * The JSON names of the account API (`openapi.yaml`), written as literals. R8 renames the fields of a minified app, so
 * each one must carry its name in [SerializedName]: a debug build works without it and a release build does not.
 * A new DTO of `CloudSaveDtos.kt` has to be added here.
 */
internal class CloudSaveDtosTest {

    @Test
    fun `Given the DTOs When their fields are inspected Then each one is exposed with its JSON name`() {
        val expectedNames = mapOf(
            CloudSaveErrorDto::class.java to setOf("error", "message"),
            SaveWrittenDto::class.java to setOf("version", "updatedAt"),
            AccountDto::class.java to setOf("uid", "providers", "createdAt", "save"),
            AccountSaveDto::class.java to setOf("version", "schemaVersion", "sizeBytes", "updatedAt", "platform"),
        )
        val fields = expectedNames.keys.flatMap { dto -> jsonFieldsOf(dto) }

        assertEquals(
            "Fields without @SerializedName",
            emptyList<String>(),
            fields.filterNot { field -> field.isAnnotationPresent(SerializedName::class.java) }.map(::nameOf),
        )
        assertEquals(
            "Fields without @Expose",
            emptyList<String>(),
            fields.filterNot { field -> field.isAnnotationPresent(Expose::class.java) }.map(::nameOf),
        )
        assertEquals(
            expectedNames,
            expectedNames.mapValues { (dto, _) ->
                jsonFieldsOf(dto).map { field -> field.getAnnotation(SerializedName::class.java)?.value }.toSet()
            },
        )
    }

    private fun jsonFieldsOf(
        dto: Class<*>,
    ): List<Field> = dto.declaredFields
        .filterNot { field -> field.isSynthetic || Modifier.isStatic(field.modifiers) }

    private fun nameOf(
        field: Field,
    ): String = "${field.declaringClass.simpleName}.${field.name}"
}
