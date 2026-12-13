# Разработка

## Сборка

Требуются JDK 21 (Gradle daemon toolchain), Android SDK Platform 37 и Android SDK
Build Tools, выбранные Android Gradle Plugin. Минимальная версия устройства —
Android 7.0 (API 24). Версии зависимостей зафиксированы в
[`gradle/libs.versions.toml`](../gradle/libs.versions.toml).

Откройте проект в Android Studio и укажите путь к Android SDK в локальном
`local.properties` либо через `ANDROID_HOME`. Этот файл не входит в Git.
При первой сборке Gradle скачивает необходимые инструменты и зависимости.

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest lintDebug
./gradlew assembleRelease
```

Release собирается с R8 и удалением неиспользуемых ресурсов. Ключ подписи в
репозитории отсутствует: release APK необходимо подписать собственным ключом.
Идентификатор приложения пока `com.example.mywallet`.

Для Android-тестов подключите отдельный тестовый телефон или эмулятор:

```sh
./gradlew connectedDebugAndroidTest
```

Эти тесты меняют данные приложения. Не запускайте их на установке с нужными картами.

## Структура

- `app/src/main/java` — Android-экраны, камера, распознавание и хранилище.
- `app/src/commonMain/kotlin` — Compose UI, подключённый к Android source set;
  отдельной multiplatform-сборки сейчас нет.
- `app/src/test` и `app/src/androidTest` — логика и тесты на Android.
- [`docs/card-recognition.md`](card-recognition.md) — устройство распознавания.
- [`docs/PUBLISHING.md`](PUBLISHING.md) — безопасная подготовка к GitHub.
- [`docs/RELEASING.md`](RELEASING.md) — подпись APK и выпуск релиза.

## Сторонние материалы

Встроенные логотипы магазинов временно удалены. В интерфейсе используются
названия и буквенные значки; каталог для поиска и OCR сохранён.
Модели Tesseract сопровождаются [лицензией](../app/src/main/assets/ocr/LICENSE.txt)
и [описанием происхождения](../app/src/main/assets/ocr/README.md).
Лицензия на собственный код проекта пока не выбрана.
