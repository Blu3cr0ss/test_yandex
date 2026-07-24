# Запуск
`./gradlew test` либо `docker build -t test_yandex . && docker run test_yandex`

Тесты <b>[PublicResourcesTest.change_settings](https://github.com/Blu3cr0ss/test_yandex/blob/main/src/test/kotlin/PublicResourcesTest.kt#L64)</b> и <b>[TrashResourcesTest.restore](https://github.com/Blu3cr0ss/test_yandex/blob/main/src/test/kotlin/TrashResourcesTest.kt#L39)</b> сейчас игнорируются из-за кривого API (в коде описание)
