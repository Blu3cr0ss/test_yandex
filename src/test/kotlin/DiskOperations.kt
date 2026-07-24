import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(PermanentFilesExtension::class, CleanupExtension::class)
class DiskOperations {
    @Test
    fun `Невалидная операция`() {
        client.get().uri("/disk/operations/nonexistent").exchange().expectStatus().is4xxClientError
    }

    @Test
    fun `Валидная операция`() {
        val path = "test_dir/uploaded"
        ResourceCleanup.track(path)

        val operationId = client.post().uri {
            it.path("/disk/resources/upload")
                .queryParam("path", path)
                .queryParam("url", "https://broodolog.ru")
                .build()
        }.exchangeSuccessfully().returnResult().operationId()
        client.get().uri("/disk/operations/$operationId").exchange().expectStatus().is2xxSuccessful
    }
}