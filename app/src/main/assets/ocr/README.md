# Локальное распознавание названий магазинов

Модели Tesseract LSTM `rus` и `eng` из официального `tessdata_fast`, тег 4.1.0:
https://github.com/tesseract-ocr/tessdata_fast/tree/4.1.0

SHA-256:
- eng.traineddata: 7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2
- rus.traineddata: e16e5e036cce1d9ec2b00063cf8b54472625b9e14d893a169e2b0dedeb4df225

Лицензия Apache 2.0 находится в LICENSE.txt. Android-обёртка:
https://github.com/adaptech-cz/Tesseract4Android/tree/4.9.0 (Apache 2.0).
Она использует Tesseract, Leptonica, libjpeg и libpng; их лицензии указаны в
официальном README проекта. Файлы копируются в noBackupFilesDir при первом
использовании. Приложение не загружает модели или изображения из сети.

Словарь собственных имён формируется из `StoreBrands` (`StoreCatalog.kt`)
при каждом распознавании. В нём 117 сетей, варианты написания и домены.
Этот словарь помогает готовому OCR; веса языковых моделей не изменяются.
