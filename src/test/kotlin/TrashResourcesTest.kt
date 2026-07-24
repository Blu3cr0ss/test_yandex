import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class TrashResourcesTest {
    @Test
    fun get() {
        client.get().uri("/disk/trash/resources")
            .exchangeSuccessfully()
    }

    @Test
    fun clear() {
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
    fun restore() {
        // Максимально простая логика - скопировать, переместить в корзину, восстановить, удалить окончательно
        // Из документации: Путь к восстанавливаемому ресурсу ОТНОСИТЕЛЬНО КОРНЕВОГО КАТАЛОГА КОРЗИНЫ.
        // Заходим в корзину, файл 1M_copy_to_restore появился как и надо, а запрос возвращает 404. Баг API ???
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
    }
}