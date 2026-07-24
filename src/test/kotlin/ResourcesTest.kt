import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.core.io.ClassPathResource
import org.springframework.http.MediaType
import org.springframework.web.reactive.function.BodyInserters
import java.io.File
import java.net.URI
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.util.UUID

@ExtendWith(PermanentFilesExtension::class, CleanupExtension::class)
class ResourcesTest {
    @Test
    fun `Создание папки`() {
        val path = "test_dir/test_${UUID.randomUUID()}"
        ResourceCleanup.track(path)
        client.put()
            .uri {
                it.path("/disk/resources")
                    .queryParam("path", path).build()
            }
            .exchangeSuccessfully()
    }

    @Test
    fun `Загрузка локального файла`() {
        val path = "test_dir/testfile_${UUID.randomUUID()}.mp4"
        ResourceCleanup.track(path)
        val href = client.get().uri {
            it.path("/disk/resources/upload").queryParam("path", path).build()
        }.exchangeSuccessfully().returnResult()
            .responseBodyContent.run(objectMapper::readTree)["href"].textValue()

        client.put().uri(href).body(BodyInserters.fromResource(ClassPathResource("testfile.mp4")))
            .exchangeSuccessfully()
    }

    @Test
    fun `Получение метадаты`() {
        client.get().uri {
            it.path("/disk/resources").queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully().expectBody().consumeWith {
            Assertions.assertEquals(1048576, objectMapper.readTree(it.responseBody)["size"].intValue())
        }
    }

    @Test
    fun `Добавление и удаление пользовательских аттрибутов`() {
        val attr = mapOf(UUID.randomUUID() to UUID.randomUUID())
        client.patch().uri {
            it.path("/disk/resources").queryParam("path", "test_dir/1M").build()
        }
            .contentType(MediaType.APPLICATION_JSON)
            .body(
                BodyInserters.fromValue(
                    objectMapper.writeValueAsString(mapOf("custom_properties" to attr))
                )
            )
            .exchangeSuccessfully()
            .expectBody().consumeWith {
                Assertions.assertEquals(
                    attr.values.first().toString(),
                    objectMapper.readTree(it.responseBody)["custom_properties"][attr.keys.first()
                        .toString()].textValue()
                )
            }

        client.patch().uri {
            it.path("/disk/resources").queryParam("path", "test_dir/1M").build()
        }
            .contentType(MediaType.APPLICATION_JSON)
            .body(
                BodyInserters.fromValue(
                    objectMapper.writeValueAsString(
                        mapOf("custom_properties" to mapOf(attr.keys.first() to null))
                    )
                )
            )
            .exchangeSuccessfully()
            .expectBody().consumeWith {
                Assertions.assertNull(
                    objectMapper.readTree(it.responseBody)["custom_properties"][attr.keys.first()
                        .toString()]
                )
            }
    }

    @Test
    fun `Копирование файла`() {
        client.post().uri {
            it.path("/disk/resources/copy")
                .queryParam("from", "test_dir/1M")
                .queryParam("path", "test_dir/1M_COPY").build()
        }.exchangeSuccessfully()
        ResourceCleanup.track("test_dir/1M_COPY")
    }

    @Test
    fun `Получение ссылки для загрузки`() {
        val href = client.get().uri {
            it.path("/disk/resources/download")
                .queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let { objectMapper.readTree(it) }["href"].textValue()
        Assertions.assertEquals("https", URI(href).scheme)
    }

    @Test
    fun `Получение списка файлов упорядоченного по имени`() {
        client.get().uri {
            it.path("/disk/resources/files")
                .queryParam("path", "test_dir")
                .queryParam("fields", "items.path,items.size,items.md5")
                .build()
        }.exchangeSuccessfully()
    }

    @Test
    fun `Получение списка файлов упорядоченного по дате загрузки`() {
        client.get().uri {
            it.path("/disk/resources/last-uploaded")
                .queryParam("path", "test_dir")
                .queryParam("fields", "items.path,items.size,items.md5")
                .build()
        }.exchangeSuccessfully()
    }

    @Test
    fun `Перемещение файла`() {
        client.post().uri {
            it.path("/disk/resources/move")
                .queryParam("from", "test_dir/1M")
                .queryParam("path", "test_dir/1M_MOVED").build()
        }.exchangeSuccessfully()
        client.post().uri {
            it.path("/disk/resources/move")
                .queryParam("from", "test_dir/1M_MOVED")
                .queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully()
    }

    @Test
    fun `Публикация и анпубликация папки`() {
        var path = "test_dir/publishing"
        client.put().uri { it.path("/disk/resources").queryParam("path", path).build() }
            .exchangeSuccessfully()
        ResourceCleanup.track(path)

        client.put().uri {
            it.path("/disk/resources/publish")
                .queryParam("path", path).build()
        }.exchangeSuccessfully()

        client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", path).build()
        }.exchangeSuccessfully().expectBody().consumeWith {
            Assertions.assertTrue(
                objectMapper.readTree(it.responseBody)["items"].any { it["name"].textValue() == "publishing" }
            )
        }

        client.put().uri {
            it.path("/disk/resources/unpublish")
                .queryParam("path", path).build()
        }.exchangeSuccessfully()

        client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", path).build()
        }.exchangeSuccessfully().expectBody().consumeWith {
            Assertions.assertTrue(
                objectMapper.readTree(it.responseBody)["items"].none { it["name"].textValue() == "publishing" }
            )
        }
    }

    @Test
    fun `Загрузка файла по ссылке`() {
        val operationId = client.post().uri {
            it.path("/disk/resources/upload")
                .queryParam("path", "test_dir/uploaded")
                .queryParam("url", "https://broodolog.ru")
                .build()
        }.exchangeSuccessfully()
            .returnResult().operationId()
        waitForOperation(operationId)
        ResourceCleanup.track("test_dir/uploaded")
    }
}