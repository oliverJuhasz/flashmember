package flashmember.android

import android.app.Application
import android.content.Context
import flashmember.core.FileStorage
import flashmember.core.Flashmember

class FlashmemberApplication : Application() {
    /** The one core that the screens and the widgets share. Its actions belong on the main thread. */
    val core: Flashmember by lazy { Flashmember(FileStorage(filesDir.path)) }
}

val Context.core: Flashmember get() = (applicationContext as FlashmemberApplication).core
