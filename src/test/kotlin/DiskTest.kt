import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(PermanentFilesExtension::class, CleanupExtension::class)
class DiskTest {
    @Test
    fun `Получение метадаты с плохой авторизацией`() {
        client
            .get()
            .uri("/disk")
            .header("Authorization", "")
            .exchange()
            .expectStatus().isUnauthorized
        client
            .get()
            .uri("/disk")
            .header("Authorization", "OAuth invalid")
            .exchange()
            .expectStatus().isUnauthorized
    }

    @Test
    fun `Получение метадаты с неправильным методом`() {
        client.post()
            .uri("/disk")
            .exchange()
            .expectStatus().isEqualTo(405)
        client.delete()
            .uri("/disk")
            .exchange()
            .expectStatus().isEqualTo(405)
    }

    @Test
    fun `Получение метадаты`() {
        client.get()
            .uri("/disk")
            .exchangeSuccessfully()
    }

    @Test
    fun `Получение метадаты с выбранными полями`() {
        val expectedFields = listOf("total_space", "used_space")
        client.get().uri {
            it.path("/disk")
                .queryParam("fields", expectedFields.joinToString(","))
                .build()
        }.exchangeSuccessfully()
            .expectBody()
            .consumeWith {
                val fields = objectMapper.readTree(it.responseBody).fieldNames().asSequence().toList()
                Assertions.assertEquals(expectedFields, fields)
            }
    }
}