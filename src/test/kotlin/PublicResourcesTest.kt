import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.body
import org.springframework.web.reactive.function.BodyInserters
import java.net.URI

class PublicResourcesTest {
    @Test
    fun metadata_link() {
        client.get().uri {
            it.path("/disk/public/resources")
                .queryParam("public_key", "https://yadi.sk/i/AJg4bsNQlFdcqw").build()
        }.exchangeSuccessfully()
            .expectBody().consumeWith {
                Assertions.assertEquals("public.jpg", objectMapper.readTree(it.responseBody)["name"].textValue())
            }
    }

    @Test
    fun metadata_pkey() {
        client.get().uri {
            it.path("/disk/public/resources")
                .queryParam(
                    "public_key",
                    "Bn3CxB9m2/yMht6EgkYcYMjRKenj/ZLwZCITHxL3edLtafbOOMJkeqzNnTuLzdZ5q/J6bpmRyOJonT3VoXnDag=="
                ).build()
        }.exchangeSuccessfully()
            .expectBody().consumeWith {
                Assertions.assertEquals("public.jpg", objectMapper.readTree(it.responseBody)["name"].textValue())
            }
    }

    @Test
    fun download_file() {
        val href = client.get().uri {
            it.path("/disk/resources/download")
                .queryParam("path", "test_dir/public.jpg").build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let { objectMapper.readTree(it) }["href"].textValue()
        Assertions.assertEquals("https", URI(href).scheme)
    }

    @Test
    fun change_settings() {
//        Почему то позвращает 404 DiskNotFoundError. Ресурс в публичном доступе, path используется как и в других тестах,
//        в документации ничего не сказано про другой формат path или что то в этом духе. Предполагаю это баг API
        client.patch().uri {
            it.path("/disk/public/resources/public-settings")
                .queryParam("path", "test_dir/public.jpg").build()
        }
            .contentType(MediaType.APPLICATION_JSON)
            .body(
                BodyInserters.fromValue(
                    """
                {
                  "password": "1234",
                  "accesses": [
                    {
                      "type": "macro",
                      "macros": ["all"],
                      "rights": ["read","write"]
                    }
                  ]
                }
            """.trimIndent()
                )
            )
            .exchangeSuccessfully()
    }

    @Test
    fun save_file_and_delete() {
        val href = client.post().uri {
            it.path("/disk/public/resources/save-to-disk")
                .queryParam("name", "temp_public_file.jpg")
                .queryParam(
                    "public_key",
                    "Bn3CxB9m2/yMht6EgkYcYMjRKenj/ZLwZCITHxL3edLtafbOOMJkeqzNnTuLzdZ5q/J6bpmRyOJonT3VoXnDag=="
                ).build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let { objectMapper.readTree(it) }["href"].textValue()
        Assertions.assertEquals("https", URI(href).scheme)
        client.delete().uri {
            it.path("/disk/resources")
                .queryParam("path", "Загрузки/temp_public_file.jpg")
                .queryParam("permanently", true)
                .build()
        }.exchangeSuccessfully()

    }
}