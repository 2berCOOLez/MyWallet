package com.example.mywallet.code

internal fun combineCardSides(front: CardPhotoRecognition?, back: CardPhotoRecognition?): CardPhotoRecognition {
    val sides = listOfNotNull(front, back)
    return CardPhotoRecognition(
        codes = sides.flatMap { it.codes }.distinct(),
        storeName = sides.mapNotNull { it.storeName }.distinct().singleOrNull()
    )
}
