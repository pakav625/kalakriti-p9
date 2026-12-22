package com.example.ui.viewmodel.coordinators

import com.example.data.auth.AuthenticatedIdentity
import com.example.data.repository.CloudUrlPolicy
import com.example.data.repository.StoredSession
import com.example.domain.model.AuthMethod
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole

/**
 * Pure coordinator handling profile hydration, merge precedence, and onboarding gate rules.
 * Kept stateless so all auth/profile rules are directly unit-testable without Android dependencies.
 */
object ProfileAuthCoordinator {

    fun buildProfileFromSession(session: StoredSession): UserProfile = UserProfile(
        id = session.userId,
        fullName = session.fullName,
        phoneNumber = session.phoneNumber,
        email = session.email,
        role = session.role ?: UserRole.BUYER,
        studioOrCity = session.studioOrCity,
        bio = session.bio,
        craftSpecialty = session.craftSpecialty,
        avatarUrl = session.avatarUrl,
        isOnboarded = session.isOnboarded,
        authMethod = AuthMethod.GOOGLE,
        shippingAddress = session.shippingAddress,
        city = session.city,
        state = session.state,
        pinCode = session.pinCode
    )

    fun isOnboardingIncomplete(profile: UserProfile?): Boolean =
        profile != null && !profile.hasCompleteOnboarding()

    /**
     * Merges remote, queued-offline, local session, and Google identity profile snapshots
     * without wiping non-blank fields or replacing permanent cloud avatar URLs with local URIs.
     */
    fun mergeProfilesPreservingData(
        remote: UserProfile?,
        local: StoredSession?,
        identity: AuthenticatedIdentity?,
        queuedProfile: UserProfile?
    ): UserProfile? {
        val uid = remote?.id
            ?: queuedProfile?.id
            ?: identity?.uid
            ?: local?.userId?.takeIf { it.isNotBlank() }
            ?: return null
        val sameLocal = local?.takeIf { it.userId == uid }
        val baseRole = queuedProfile?.role ?: remote?.role ?: sameLocal?.role ?: UserRole.BUYER

        val avatarCandidates = listOf(
            queuedProfile?.avatarUrl,
            remote?.avatarUrl,
            sameLocal?.avatarUrl,
            identity?.avatarUrl
        )
        val bestAvatar = avatarCandidates.firstOrNull { CloudUrlPolicy.isPermanentCloudUrl(it) }
            ?: avatarCandidates.firstOrNull { !it.isNullOrBlank() && !CloudUrlPolicy.isEphemeralLocalUrl(it) }

        return UserProfile(
            id = uid,
            fullName = queuedProfile?.fullName?.takeIf { it.isNotBlank() }
                ?: remote?.fullName?.takeIf { it.isNotBlank() }
                ?: sameLocal?.fullName?.takeIf { it.isNotBlank() }
                ?: identity?.fullName.orEmpty(),
            phoneNumber = queuedProfile?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: remote?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: sameLocal?.phoneNumber.orEmpty(),
            email = queuedProfile?.email?.takeIf { it.isNotBlank() }
                ?: remote?.email?.takeIf { it.isNotBlank() }
                ?: sameLocal?.email?.takeIf { it.isNotBlank() }
                ?: identity?.email.orEmpty(),
            role = baseRole,
            studioOrCity = queuedProfile?.studioOrCity?.takeIf { it.isNotBlank() }
                ?: remote?.studioOrCity?.takeIf { it.isNotBlank() }
                ?: sameLocal?.studioOrCity.orEmpty(),
            bio = queuedProfile?.bio?.takeIf { it.isNotBlank() }
                ?: remote?.bio?.takeIf { it.isNotBlank() }
                ?: sameLocal?.bio.orEmpty(),
            craftSpecialty = queuedProfile?.craftSpecialty?.takeIf { it.isNotBlank() }
                ?: remote?.craftSpecialty?.takeIf { it.isNotBlank() }
                ?: sameLocal?.craftSpecialty.orEmpty(),
            avatarUrl = bestAvatar,
            isOnboarded = (queuedProfile?.isOnboarded == true) ||
                (remote?.isOnboarded == true) ||
                (sameLocal?.isOnboarded == true),
            authMethod = AuthMethod.GOOGLE,
            yearsOfExperience = maxOf(
                queuedProfile?.yearsOfExperience ?: 0,
                remote?.yearsOfExperience ?: 0
            ),
            shippingAddress = queuedProfile?.shippingAddress?.takeIf { it.isNotBlank() }
                ?: remote?.shippingAddress?.takeIf { it.isNotBlank() }
                ?: sameLocal?.shippingAddress.orEmpty(),
            city = queuedProfile?.city?.takeIf { it.isNotBlank() }
                ?: remote?.city?.takeIf { it.isNotBlank() }
                ?: sameLocal?.city.orEmpty(),
            state = queuedProfile?.state?.takeIf { it.isNotBlank() }
                ?: remote?.state?.takeIf { it.isNotBlank() }
                ?: sameLocal?.state.orEmpty(),
            pinCode = queuedProfile?.pinCode?.takeIf { it.isNotBlank() }
                ?: remote?.pinCode?.takeIf { it.isNotBlank() }
                ?: sameLocal?.pinCode.orEmpty()
        )
    }
}
