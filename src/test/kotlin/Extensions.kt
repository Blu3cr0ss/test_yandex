import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeAllCallback
import org.junit.jupiter.api.extension.ExtensionContext
import org.springframework.core.io.ByteArrayResource
import org.springframework.core.io.Resource
import org.springframework.web.reactive.function.BodyInserters


class PermanentFilesExtension : BeforeAllCallback {
    override fun beforeAll(context: ExtensionContext) {
        ensureDir()
        ensureFile1M()
        ensurePublicFile()
    }

    private fun resourceExists(path: String): Boolean =
        client.get().uri { it.path("/disk/resources").queryParam("path", path).build() }
            .exchange()
            .returnResult(String::class.java)
            .status
            .is2xxSuccessful

    private fun ensureDir() {
        if (resourceExists("test_dir")) return
        client.put().uri { it.path("/disk/resources").queryParam("path", "test_dir").build() }
            .exchangeSuccessfully()
    }

    private fun ensureFile1M() {
        if (resourceExists("test_dir/1M")) return
        val href = client.get().uri {
            it.path("/disk/resources/upload").queryParam("path", "test_dir/1M").build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let(objectMapper::readTree)["href"].textValue()
        client.put().uri(href)
            .body(BodyInserters.fromResource(ByteArrayResource(ByteArray(1_048_576))))
            .exchangeSuccessfully()
    }

    private fun ensurePublicFile() {
        if (resourceExists("test_dir/public.jpg")) return
        val href = client.get().uri {
            it.path("/disk/resources/upload").queryParam("path", "test_dir/public.jpg").build()
        }.exchangeSuccessfully()
            .returnResult().responseBodyContent.let(objectMapper::readTree)["href"].textValue()
        client.put().uri(href)
            .body(BodyInserters.fromValue(javaClass.getResourceAsStream("public.jpg")!!.readAllBytes()))
            .exchangeSuccessfully()
        client.put().uri {
            it.path("/disk/resources/publish")
                .queryParam("path", "test_dir/public.jpg").build()
        }.exchangeSuccessfully()
    }
}

object ResourceCleanup {
    private val pending = arrayListOf<String>()
    fun track(path: String) {
        pending.add(path)
    }

    fun flushAndClear() {
        pending.asReversed().forEach { path ->
            client.delete().uri {
                it.path("/disk/resources")
                    .queryParam("path", path)
                    .queryParam("permanently", true)
                    .build()
            }.exchange()
        }
        pending.clear()
    }
}

class CleanupExtension : AfterEachCallback {
    override fun afterEach(context: ExtensionContext) {
        ResourceCleanup.flushAndClear()
    }
}

