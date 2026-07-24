import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import org.springframework.http.MediaType
import org.springframework.web.reactive.function.BodyInserters
import java.io.File
import java.net.URI
import java.nio.channels.FileChannel
import java.nio.file.Path
import java.util.UUID

class ResourcesTest {
    @Test
    fun create_dir_and_remove_dir() {
        val path = "test_dir/test_${UUID.randomUUID()}"
        client.put()
            .uri {
                it.path("/disk/resources")
                    .queryParam("path", path).build()
            }
            .exchangeSuccessfully()
        client.delete()
            .uri {
                it.path("/disk/resources")
                    .queryParam("path", path)
                    .queryParam("permanently", true)
                    .build()
            }
            .exchangeSuccessfully()
    }

    @Test
    fun upload_file() {
        val path = "test_dir/testfile_${UUID.randomUUID()}.mp4"
        val href = client.get().uri {
            it.path("/disk/resources/upload").queryParam("path", path).build()
        }.exchangeSuccessfully().returnResult()
            .responseBodyContent.run(objectMapper::readTree)["href"].textValue()

        client.put().uri(href).body(BodyInserters.fromResource(ClassPathResource("testfile.mp4")))
            .exchangeSuccessfully()
        client.delete()
            .uri {
                it.path("/disk/resources")
                    .queryParam("path", path)
                    .queryParam("permanently", true)
                    .build()
            }
            .exchangeSuccessfully()
    }

    @Test
    fun metadata_get() {
        client.get().uri {
            it.path("/disk/resources").queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully().expectBody().consumeWith {
            Assertions.assertEquals(1048576, objectMapper.readTree(it.responseBody)["size"].intValue())
        }
    }

    @Test
    fun user_attributes_add_and_delete() {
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
    fun copy_file_and_delete() {
        client.post().uri {
            it.path("/disk/resources/copy")
                .queryParam("from", "test_dir/1M")
                .queryParam("path", "test_dir/1M_COPY").build()
        }.exchangeSuccessfully()
        client.delete().uri {
            it.path("/disk/resources")
                .queryParam("permanently", true)
                .queryParam("path", "test_dir/1M_COPY").build()
        }.exchangeSuccessfully()
    }

    @Test
    fun download_file() {
        val href = client.get().uri {
            it.path("/disk/resources/download")
                .queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let { objectMapper.readTree(it) }["href"].textValue()
        Assertions.assertEquals("https", URI(href).scheme)
    }

    @Test
    fun get_files() {
        client.get().uri {
            it.path("/disk/resources/files")
                .queryParam("path", "test_dir")
                .queryParam("fields", "items.path,items.size,items.md5")
                .build()
        }.exchangeSuccessfully()
    }

    @Test
    fun last_uploaded() {
        client.get().uri {
            it.path("/disk/resources/last-uploaded")
                .queryParam("path", "test_dir")
                .queryParam("fields", "items.path,items.size,items.md5")
                .build()
        }.exchangeSuccessfully()
    }

    @Test
    fun move() {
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
    fun publishing() {
        var published = client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", "test_dir").build()
        }.exchangeSuccessfully().returnResult().responseBodyContent!!.decodeToString()
            .let(objectMapper::readTree)["items"].asIterable().map { it["name"].textValue() }
        Assertions.assertFalse(published.contains("1M"))

        client.put().uri {
            it.path("/disk/resources/publish")
                .queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully()

        published = client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", "test_dir").build()
        }.exchangeSuccessfully().returnResult().responseBodyContent!!.decodeToString()
            .let(objectMapper::readTree)["items"].asIterable().map { it["name"].textValue() }
        Assertions.assertTrue(published.contains("1M"))

        client.put().uri {
            it.path("/disk/resources/unpublish")
                .queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully()

        published = client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", "test_dir").build()
        }.exchangeSuccessfully().returnResult().responseBodyContent!!.decodeToString()
            .let(objectMapper::readTree)["items"].asIterable().map { it["name"].textValue() }
        Assertions.assertFalse(published.contains("1M"))

    }

    @Test
    fun upload() {
        val operationId = client.post().uri {
            it.path("/disk/resources/upload")
                .queryParam("path", "test_dir/uploaded")
                .queryParam("url", "https://broodolog.ru")
                .build()
        }.exchangeSuccessfully()
            .returnResult().operationId()
        waitForOperation(operationId)
        client.delete().uri {
            it.path("/disk/resources")
                .queryParam("permanently", true)
                .queryParam("path", "test_dir/uploaded")
                .build()
        }.exchangeSuccessfully()
    }
}