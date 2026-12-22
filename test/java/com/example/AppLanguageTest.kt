package com.example

import com.example.domain.model.AppLanguage
import com.example.domain.model.CraftCategory
import com.example.domain.model.EnquiryStatus
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserRole
import com.example.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {

    @Test
    fun fromCode_resolvesKnownLanguagesAndDefaultsToEnglish() {
        assertEquals(AppLanguage.HINDI, AppLanguage.fromCode("hi"))
        assertEquals(AppLanguage.GUJARATI, AppLanguage.fromCode("GU"))
        assertEquals(AppLanguage.TAMIL, AppLanguage.fromCode("ta"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("unknown"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))
    }

    @Test
    fun stringsFor_providesDistinctLocalizedLabelsAcrossAllTenLanguages() {
        val en = stringsFor(AppLanguage.ENGLISH)
        assertEquals("Language", en.language)

        val nonEnglish = AppLanguage.entries.filter { it != AppLanguage.ENGLISH }
        assertEquals(9, nonEnglish.size)

        nonEnglish.forEach { lang ->
            val s = stringsFor(lang)
            val label = "language=${lang.code}"

            assertTrue("$label appName blank", s.appName.isNotBlank())
            assertTrue("$label tagline blank", s.tagline.isNotBlank())
            assertNotEquals("$label navHome", en.navHome, s.navHome)
            assertNotEquals("$label navProducts", en.navProducts, s.navProducts)
            assertNotEquals("$label navExplore", en.navExplore, s.navExplore)
            assertNotEquals("$label navProfile", en.navProfile, s.navProfile)
            assertNotEquals("$label welcomeTitle", en.welcomeTitle, s.welcomeTitle)
            assertNotEquals("$label authTitle", en.authTitle, s.authTitle)
            assertNotEquals("$label roleSelectHeading", en.roleSelectHeading, s.roleSelectHeading)
            assertNotEquals("$label quickAddTitle", en.quickAddTitle, s.quickAddTitle)
            assertNotEquals("$label myProductsTitle", en.myProductsTitle, s.myProductsTitle)
            assertNotEquals("$label addCraftTitle", en.addCraftTitle, s.addCraftTitle)
            assertNotEquals("$label exploreSubtitle", en.exploreSubtitle, s.exploreSubtitle)
            assertNotEquals("$label craftCategoriesTitle", en.craftCategoriesTitle, s.craftCategoriesTitle)
            assertNotEquals("$label craftDetailsTitle", en.craftDetailsTitle, s.craftDetailsTitle)
            assertNotEquals("$label myEnquiriesTitle", en.myEnquiriesTitle, s.myEnquiriesTitle)
            assertNotEquals("$label editProfile", en.editProfile, s.editProfile)
            assertNotEquals("$label savedCraftsTitle", en.savedCraftsTitle, s.savedCraftsTitle)
            assertNotEquals("$label messagesTitle", en.messagesTitle, s.messagesTitle)
            assertNotEquals("$label language", en.language, s.language)
            assertNotEquals("$label privacyPolicy", en.privacyPolicy, s.privacyPolicy)
            assertNotEquals("$label termsConditions", en.termsConditions, s.termsConditions)
            assertNotEquals("$label contactSupport", en.contactSupport, s.contactSupport)
            assertNotEquals("$label sendEnquiry", en.sendEnquiry, s.sendEnquiry)
            assertNotEquals("$label cancel", en.cancel, s.cancel)
            assertNotEquals("$label delete", en.delete, s.delete)

            CraftCategory.entries.forEach { cat ->
                assertNotEquals("$label category $cat", en.categoryName(cat), s.categoryName(cat))
                assertNotEquals("$label categoryShort $cat", en.categoryShortName(cat), s.categoryShortName(cat))
                assertNotEquals("$label categoryRegion $cat", en.categoryRegion(cat), s.categoryRegion(cat))
            }
            ProductStatus.entries.forEach { st ->
                assertNotEquals("$label productStatus $st", en.productStatus(st), s.productStatus(st))
            }
            EnquiryStatus.entries.forEach { st ->
                assertNotEquals("$label enquiryStatus $st", en.enquiryStatus(st), s.enquiryStatus(st))
            }
            UserRole.entries.forEach { role ->
                assertNotEquals("$label roleLabel $role", en.roleLabel(role), s.roleLabel(role))
                assertNotEquals("$label roleSubtitle $role", en.roleSubtitle(role), s.roleSubtitle(role))
            }
            ImageEnhancementPreset.entries.forEach { preset ->
                assertNotEquals("$label preset $preset", en.enhancementLabel(preset), s.enhancementLabel(preset))
            }
            assertTrue("$label languageHintMiniSentence blank", s.languageHintMiniSentence.isNotBlank())
            assertNotEquals("$label languageHintMiniSentence", en.languageHintMiniSentence, s.languageHintMiniSentence)
            assertTrue("$label deleteProductMessage missing title", s.deleteProductMessage("Vase").contains("Vase"))
            assertTrue("$label listingPublishedBody missing title", s.listingPublishedBody("Diya").contains("Diya"))
            assertTrue("$label defaultEnquiryMessage missing title", s.defaultEnquiryMessage("Saree").contains("Saree"))
            assertTrue("$label docLangBody missing label", s.docLangBody("TEST_LANG").contains("TEST_LANG"))
        }
        assertTrue("English languageHintMiniSentence blank", en.languageHintMiniSentence.isNotBlank())
    }

    @Test
    fun displayLabel_includesNativeScriptAndEnglishName() {
        assertEquals("English", AppLanguage.ENGLISH.displayLabel)
        assertEquals("हिन्दी (Hindi)", AppLanguage.HINDI.displayLabel)
        assertEquals("ગુજરાતી (Gujarati)", AppLanguage.GUJARATI.displayLabel)
    }
}
