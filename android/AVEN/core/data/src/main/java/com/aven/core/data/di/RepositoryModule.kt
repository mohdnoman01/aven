package com.aven.core.data.di

import com.aven.core.data.repository.AuthRepositoryImpl
import com.aven.core.data.repository.CommunityDiscussionRepositoryImpl
import com.aven.core.data.repository.ConversationRepositoryImpl
import com.aven.core.data.repository.CommunityRepositoryImpl
import com.aven.core.data.repository.FeedbackRepositoryImpl
import com.aven.core.data.repository.FollowRepositoryImpl
import com.aven.core.data.repository.FriendRepositoryImpl
import com.aven.core.data.repository.InterestRepositoryImpl
import com.aven.core.data.repository.MessageRepositoryImpl
import com.aven.core.data.repository.NotificationRepositoryImpl
import com.aven.core.data.repository.PremiumRepositoryImpl
import com.aven.core.data.repository.ProfileRepositoryImpl
import com.aven.core.data.repository.ProfileSuggestionRepositoryImpl
import com.aven.core.data.repository.RoomAdminRepositoryImpl
import com.aven.core.data.repository.RoomRepositoryImpl
import com.aven.core.data.repository.SafetyRepositoryImpl
import com.aven.core.data.repository.SearchRepositoryImpl
import com.aven.core.data.repository.StoryRepositoryImpl
import com.aven.core.data.repository.UserRepositoryImpl
import com.aven.core.domain.repository.AuthRepository
import com.aven.core.domain.repository.CommunityDiscussionRepository
import com.aven.core.domain.repository.ConversationRepository
import com.aven.core.domain.repository.CommunityRepository
import com.aven.core.domain.repository.FeedbackRepository
import com.aven.core.domain.repository.FollowRepository
import com.aven.core.domain.repository.FriendRepository
import com.aven.core.domain.repository.InterestRepository
import com.aven.core.domain.repository.MessageRepository
import com.aven.core.domain.repository.NotificationRepository
import com.aven.core.domain.repository.PremiumRepository
import com.aven.core.domain.repository.ProfileRepository
import com.aven.core.domain.repository.ProfileSuggestionRepository
import com.aven.core.domain.repository.RoomAdminRepository
import com.aven.core.domain.repository.RoomRepository
import com.aven.core.domain.repository.SafetyRepository
import com.aven.core.domain.repository.SearchRepository
import com.aven.core.domain.repository.StoryRepository
import com.aven.core.domain.repository.UserRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(
        impl: UserRepositoryImpl
    ): UserRepository

    @Binds
    @Singleton
    abstract fun bindCommunityRepository(
        impl: CommunityRepositoryImpl
    ): CommunityRepository

    @Binds
    @Singleton
    abstract fun bindMessageRepository(
        impl: MessageRepositoryImpl
    ): MessageRepository

    @Binds
    @Singleton
    abstract fun bindInterestRepository(
        impl: InterestRepositoryImpl
    ): InterestRepository

    @Binds
    @Singleton
    abstract fun bindRoomRepository(
        impl: RoomRepositoryImpl
    ): RoomRepository

    @Binds
    @Singleton
    abstract fun bindProfileRepository(
        impl: ProfileRepositoryImpl
    ): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindFriendRepository(
        impl: FriendRepositoryImpl
    ): FriendRepository

    @Binds
    @Singleton
    abstract fun bindFollowRepository(
        impl: FollowRepositoryImpl
    ): FollowRepository

    @Binds
    @Singleton
    abstract fun bindProfileSuggestionRepository(
        impl: ProfileSuggestionRepositoryImpl
    ): ProfileSuggestionRepository

    @Binds
    @Singleton
    abstract fun bindFeedbackRepository(
        impl: FeedbackRepositoryImpl
    ): FeedbackRepository

    @Binds
    @Singleton
    abstract fun bindSearchRepository(
        impl: SearchRepositoryImpl
    ): SearchRepository

    @Binds
    @Singleton
    abstract fun bindSafetyRepository(
        impl: SafetyRepositoryImpl
    ): SafetyRepository

    @Binds
    @Singleton
    abstract fun bindRoomAdminRepository(
        impl: RoomAdminRepositoryImpl
    ): RoomAdminRepository

    @Binds
    @Singleton
    abstract fun bindCommunityDiscussionRepository(
        impl: CommunityDiscussionRepositoryImpl
    ): CommunityDiscussionRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(
        impl: NotificationRepositoryImpl
    ): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindPremiumRepository(
        impl: PremiumRepositoryImpl
    ): PremiumRepository

    @Binds
    @Singleton
    abstract fun bindConversationRepository(
        impl: ConversationRepositoryImpl
    ): ConversationRepository

    @Binds
    @Singleton
    abstract fun bindStoryRepository(
        impl: StoryRepositoryImpl
    ): StoryRepository
}
