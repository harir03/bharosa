@file:Suppress("unused", "UNUSED_PARAMETER")

package androidx.lifecycle

class ViewModelStore

interface ViewModelStoreOwner { val viewModelStore: ViewModelStore }

abstract class ViewModel { protected open fun onCleared() {} }

open class ViewModelProvider(owner: ViewModelStoreOwner) {
    operator fun <T : ViewModel> get(modelClass: Class<T>): T = TODO()
}
