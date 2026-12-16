package com.example.bookstoremanager.data

import android.content.Context
import android.content.SharedPreferences

data class CompanyInfo(
    var name: String = "",
    var activity: String = "",
    var legalForm: String = "",
    var address: String = "",
    var wilaya: String = "",
    var commune: String = "",
    var phoneFax: String = "",
    var email: String = "",
    var website: String = "",
    var rcNumber: String = "",
    var nifNumber: String = "",
    var nisNumber: String = "",
    var ninNumber: String = "",
    var articleNumber: String = "",
    var taxRegime: String = "IFU",
    var subjectToTva: Boolean = false,
    var logoBase64: String = ""
)

class CompanyInfoManager(context: Context) {
    private val prefs: SharedPreferences = SessionStore.currentStorePrefs(context)

    fun saveCompanyInfo(info: CompanyInfo) {
        prefs.edit().apply {
            putString("comp_name", info.name)
            putString("comp_activity", info.activity)
            putString("comp_legal_form", info.legalForm)
            putString("comp_address", info.address)
            putString("comp_wilaya", info.wilaya)
            putString("comp_commune", info.commune)
            putString("comp_phone", info.phoneFax)
            putString("comp_email", info.email)
            putString("comp_website", info.website)
            putString("comp_rc", info.rcNumber)
            putString("comp_nif", info.nifNumber)
            putString("comp_nis", info.nisNumber)
            putString("comp_nin", info.ninNumber)
            putString("comp_article", info.articleNumber)
            putString("comp_tax_regime", info.taxRegime)
            putBoolean("comp_subject_tva", info.subjectToTva)
            putString("comp_logo", info.logoBase64)
            apply()
        }
    }

    fun getCompanyInfo(): CompanyInfo = CompanyInfo(
        name = prefs.getString("comp_name", "") ?: "",
        activity = prefs.getString("comp_activity", "") ?: "",
        legalForm = prefs.getString("comp_legal_form", "") ?: "",
        address = prefs.getString("comp_address", "") ?: "",
        wilaya = prefs.getString("comp_wilaya", "") ?: "",
        commune = prefs.getString("comp_commune", "") ?: "",
        phoneFax = prefs.getString("comp_phone", "") ?: "",
        email = prefs.getString("comp_email", "") ?: "",
        website = prefs.getString("comp_website", "") ?: "",
        rcNumber = prefs.getString("comp_rc", "") ?: "",
        nifNumber = prefs.getString("comp_nif", "") ?: "",
        nisNumber = prefs.getString("comp_nis", "") ?: "",
        ninNumber = prefs.getString("comp_nin", "") ?: "",
        articleNumber = prefs.getString("comp_article", "") ?: "",
        taxRegime = prefs.getString("comp_tax_regime", "IFU") ?: "IFU",
        subjectToTva = prefs.getBoolean("comp_subject_tva", false),
        logoBase64 = prefs.getString("comp_logo", "") ?: ""
    )
}
