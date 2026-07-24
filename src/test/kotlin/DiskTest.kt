import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class DiskTest {
    @Test
    fun metadata_bad_auth() {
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
    fun metadata_bad_method() {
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
    fun metadata() {
        client.get()
            .uri("/disk")
            .exchangeSuccessfully()
    }

    @Test
    fun metadata_with_fields() {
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