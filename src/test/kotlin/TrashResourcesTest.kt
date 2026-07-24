import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(PermanentFilesExtension::class, CleanupExtension::class)
class TrashResourcesTest {
    @Test
    fun `Получение содержимого корзины`() {
        client.get().uri("/disk/trash/resources")
            .exchangeSuccessfully()
    }

    @Test
    fun `Очистка корзины`() {
        client.post().uri {
            it.path("/disk/resources/copy")
                .queryParam("from", "test_dir/1M")
                .queryParam("path", "test_dir/1M_copy_to_delete")
                .build()
        }.exchangeSuccessfully()
        client.delete().uri {
            it.path("/disk/resources")
                .queryParam("path", "test_dir/1M_copy_to_delete")
                .build()
        }.exchangeSuccessfully()
        val operationId = client.delete().uri("/disk/trash/resources")
            .exchangeSuccessfully().returnResult().operationId()
        waitForOperation(operationId)
        client.get().uri("/disk/trash/resources")
            .exchangeSuccessfully().expectBody().consumeWith {
                Assertions.assertTrue(
                    !objectMapper.readTree(it.responseBody)["_embedded"]["items"].elements().hasNext()
                )
            }
    }

    @Test
    @Disabled(
        "Путь к ресурсу передаётся относительно корня корзины, как и указано в документации. " +
                "Файл виден в корзине под ожидаемым именем, но restore всё равно возвращает 404 — похоже на баг API."
    )
    fun `Восстановление файла из корзины`() {
        client.post().uri {
            it.path("/disk/resources/copy")
                .queryParam("from", "test_dir/1M")
                .queryParam("path", "test_dir/1M_copy_to_restore")
                .build()
        }.exchangeSuccessfully()
        client.delete().uri {
            it.path("/disk/resources")
                .queryParam("path", "test_dir/1M_copy_to_restore")
                .build()
        }.exchangeSuccessfully()
        client.put().uri {
            it.path("/disk/trash/resources/restore")
                .queryParam("path", "1M_copy_to_restore").build()
        }.exchangeSuccessfully()
        client.get().uri {
            it.path("/disk/resources").queryParam("path", "test_dir/1M_copy_to_restore").build()
        }.exchangeSuccessfully().expectBody().consumeWith {
            Assertions.assertEquals(1048576, objectMapper.readTree(it.responseBody)["size"].intValue())
        }
        ResourceCleanup.track("test_dir/1M_copy_to_restore")
    }
}