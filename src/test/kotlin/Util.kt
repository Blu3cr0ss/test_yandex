import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.test.web.reactive.server.ExchangeResult
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Duration

val token = object {}.javaClass.getResourceAsStream("token.txt")!!.readAllBytes().decodeToString()

val client = WebTestClient.bindToServer()
    .responseTimeout(Duration.ofSeconds(60))
    .baseUrl("https://cloud-api.yandex.net/v1")
    .defaultHeader("Authorization", "OAuth $token")
    .build()

val objectMapper = ObjectMapper()

fun waitForOperation(operationId: String, interval: Duration = Duration.ofMillis(500)) {
    do {
        val status = client.get().uri("/disk/operations/$operationId").exchangeSuccessfully()
            .returnResult().responseBodyContent!!.decodeToString().let(objectMapper::readTree)["status"]
            .textValue()
        if (status == "failed") throw RuntimeException("status: failed for $operationId")
        Thread.sleep(interval.toMillis())
    } while (status != "success")
}

fun ExchangeResult.operationId(): String {
    return this.responseBodyContent!!.decodeToString().let(objectMapper::readTree)["href"]
        .textValue().split("/").last()
}