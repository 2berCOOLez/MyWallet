package com.example.mywallet

import android.app.Activity
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import com.example.mywallet.ui.cards.CardCaptureContract
import com.example.mywallet.ui.cards.CardCaptureResult

internal fun manualCaptureOwner(): ActivityResultRegistryOwner = object : ActivityResultRegistryOwner {
    override val activityResultRegistry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I,
            options: ActivityOptionsCompat?) {
            if (contract is CardCaptureContract) dispatchResult(requestCode, Activity.RESULT_OK,
                CardCaptureResult(manualEntry = true).toIntent())
        }
    }
}
