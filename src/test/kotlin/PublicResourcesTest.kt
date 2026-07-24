import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.body
import org.springframework.web.reactive.function.BodyInserters
import java.net.URI
import java.net.URLEncoder

@ExtendWith(PermanentFilesExtension::class, CleanupExtension::class)
class PublicResourcesTest {
    @Test
    fun `Получение метадаты по ссылке`() {
        val href = client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", "test_resources/public.jpg")
                .queryParam("fields", "name,public_url")
                .build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let(objectMapper::readTree)["items"]
            .first { it["name"].textValue() == "public.jpg" }["public_url"].textValue()

        client.get().uri {
            it.path("/disk/public/resources")
                .queryParam("public_key", href).build()
        }.exchangeSuccessfully()
            .expectBody().consumeWith {
                Assertions.assertEquals("public.jpg", objectMapper.readTree(it.responseBody)["name"].textValue())
            }
    }

    @Test
    fun `Получение метадаты по ключу`() {
        val key = client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", "test_resources/public.jpg")
                .queryParam("fields", "name,public_key")
                .build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let(objectMapper::readTree)["items"]
            .first { it["name"].textValue() == "public.jpg" }["public_key"].textValue().let(URLEncoder::encode)

        client.get().uri {
            it.path("/disk/public/resources")
                .queryParam("public_key", key).build()
        }.exchangeSuccessfully()
            .expectBody().consumeWith {
                Assertions.assertEquals("public.jpg", objectMapper.readTree(it.responseBody)["name"].textValue())
            }
    }

    @Test
    fun `Получение ссылки для загрузки`() {
        val href = client.get().uri {
            it.path("/disk/resources/download")
                .queryParam("path", "test_dir/public.jpg").build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let { objectMapper.readTree(it) }["href"].textValue()
        Assertions.assertEquals("https", URI(href).scheme)
    }

    @Test
    @Disabled(
        "API возвращает 404 DiskNotFoundError, хотя path совпадает с рабочим форматом из других тестов " +
                "и ресурс опубликован. Похоже на баг API"
    )
    fun `Изменение настроек публичности`() {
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
    fun `Сохранение файла в загрузки`() {
        ResourceCleanup.track("Загрузки/temp_public_file.jpg")

        val key = client.get().uri {
            it.path("/disk/resources/public")
                .queryParam("path", "test_resources/public.jpg")
                .queryParam("fields", "name,public_key")
                .build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let(objectMapper::readTree)["items"]
            .first { it["name"].textValue() == "public.jpg" }["public_key"].textValue().let(URLEncoder::encode)

        val href = client.post().uri {
            it.path("/disk/public/resources/save-to-disk")
                .queryParam("name", "temp_public_file.jpg")
                .queryParam(
                    "public_key",
                    key
                ).build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let { objectMapper.readTree(it) }["href"].textValue()
        Assertions.assertEquals("https", URI(href).scheme)
    }
}