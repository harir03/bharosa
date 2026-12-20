// Compile-only stand-ins for the Android-only parts of AndroidX that ui2/app uses, with the
// same package, names and parameter lists as the real libraries (activity-compose 1.10,
// lifecycle 2.11, navigation-compose 2.10, compose-ui on Android). They let
// android/composecheck type-check ComposeMainActivity and the navigation on this machine,
// where Google's Maven is blocked. They are never packaged: the phone build uses the real ones.
@file:Suppress("unused", "UNUSED_PARAMETER")

package androidx.activity

open class ComponentActivity : android.app.Activity(), androidx.lifecycle.ViewModelStoreOwner {
    override val viewModelStore: androidx.lifecycle.ViewModelStore get() = TODO()
}
