// NavGurukul's own Hindi + English voice (Piper, read by sherpa-onnx 1.13.8 on the phone), as a Play Asset Delivery
// fast-follow pack: the app installs small, and Play brings these 33 MB straight after, without the learner asking.
// Until it is there, the app reads with the phone's voice (app/.../voice/NavVoice.kt).
// assets/voice: model.onnx (sha256 b52cd4b6...ace86), tokens.txt and the voice's own espeak-ng-data. Published at
// https://huggingface.co/abhishekgupta92/hindi-english-piper-voice (voice: CC BY 4.0, espeak-ng-data: GPL-3.0-or-later).
plugins { id("com.android.asset-pack") }

assetPack {
    packName.set("voicepack")
    dynamicDelivery { deliveryType.set("fast-follow") }
}
