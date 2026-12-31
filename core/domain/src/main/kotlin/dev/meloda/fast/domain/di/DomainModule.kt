package dev.meloda.fast.domain.di

import dev.meloda.fast.data.di.dataModule
import dev.meloda.fast.domain.DocumentOpener
import dev.meloda.fast.domain.AccountUseCase
import dev.meloda.fast.domain.AccountUseCaseImpl
import dev.meloda.fast.domain.GetCurrentAccountUseCase
import dev.meloda.fast.domain.GetLocalUserByIdUseCase
import dev.meloda.fast.domain.GetLocalUsersByIdsUseCase
import dev.meloda.fast.domain.GetMessageReadPeersUseCase
import dev.meloda.fast.domain.LoadConvosByIdUseCase
import dev.meloda.fast.domain.LoadUserByIdUseCase
import dev.meloda.fast.domain.LoadUsersByIdsUseCase
import dev.meloda.fast.domain.QrLoginUseCase
import dev.meloda.fast.domain.SearchUsersUseCase
import dev.meloda.fast.domain.StoreUsersUseCase
import dev.meloda.fast.domain.UploadAttachmentUseCase
import dev.meloda.fast.domain.LinkPreviewUseCase
import dev.meloda.fast.domain.PollUseCase
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val domainModule = module {
    includes(dataModule)

    singleOf(::DocumentOpener)
    singleOf(::GetLocalUserByIdUseCase)
    singleOf(::GetLocalUsersByIdsUseCase)
    singleOf(::LoadUserByIdUseCase)
    singleOf(::LoadUsersByIdsUseCase)
    singleOf(::SearchUsersUseCase)
    singleOf(::StoreUsersUseCase)

    singleOf(::AccountUseCaseImpl) bind AccountUseCase::class
    singleOf(::GetCurrentAccountUseCase)

    singleOf(::LoadConvosByIdUseCase)

    singleOf(::GetMessageReadPeersUseCase)

    singleOf(::QrLoginUseCase)

    singleOf(::UploadAttachmentUseCase)
    singleOf(::PollUseCase)
    singleOf(::LinkPreviewUseCase)
}
