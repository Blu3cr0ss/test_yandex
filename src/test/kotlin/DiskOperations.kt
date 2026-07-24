import org.junit.jupiter.api.Test

class DiskOperations {
    @Test
    fun random_op() {
        client.get().uri("/disk/operations/nonexistent").exchange().expectStatus().is4xxClientError
    }

    @Test
    fun real_op() {
        val operationId = client.post().uri {
            it.path("/disk/resources/upload")
                .queryParam("path", "test_dir/uploaded")
                .queryParam("url", "https://broodolog.ru")
                .build()
        }.exchangeSuccessfully()
            .returnResult().operationId()
        client.get().uri("/disk/operations/$operationId").exchange().expectStatus().is2xxSuccessful
        waitForOperation(operationId)
        client.delete().uri {
            it.path("/disk/resources")
                .queryParam("permanently", true)
                .queryParam("path", "test_dir/uploaded")
                .build()
        }.exchangeSuccessfully()
    }
}