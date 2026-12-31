package dev.meloda.fast.chatmaterials.di

import dev.meloda.fast.chatmaterials.ChatMaterialsViewModelImpl
import dev.meloda.fast.chatmaterials.ContactFriendsViewModel
import dev.meloda.fast.chatmaterials.ContactViewModel
import dev.meloda.fast.chatmaterials.model.MaterialType
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

val chatMaterialsModule = module {
    viewModelOf(::ContactViewModel)
    viewModelOf(::ContactFriendsViewModel)

    viewModel(named(MaterialType.PHOTO)) {
        ChatMaterialsViewModelImpl(
            materialType = MaterialType.PHOTO,
            messagesUseCase = get(),
            loadConvosByIdUseCase = get(),
            savedStateHandle = get()
        )
    }
    viewModel(named(MaterialType.AUDIO)) {
        ChatMaterialsViewModelImpl(
            materialType = MaterialType.AUDIO,
            messagesUseCase = get(),
            loadConvosByIdUseCase = get(),
            savedStateHandle = get()
        )
    }
    viewModel(named(MaterialType.VIDEO)) {
        ChatMaterialsViewModelImpl(
            materialType = MaterialType.VIDEO,
            messagesUseCase = get(),
            loadConvosByIdUseCase = get(),
            savedStateHandle = get()
        )
    }
    viewModel(named(MaterialType.FILE)) {
        ChatMaterialsViewModelImpl(
            materialType = MaterialType.FILE,
            messagesUseCase = get(),
            loadConvosByIdUseCase = get(),
            savedStateHandle = get()
        )
    }
    viewModel(named(MaterialType.LINK)) {
        ChatMaterialsViewModelImpl(
            materialType = MaterialType.LINK,
            messagesUseCase = get(),
            loadConvosByIdUseCase = get(),
            savedStateHandle = get()
        )
    }
}
