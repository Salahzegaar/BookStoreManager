package com.example.bookstoremanager.data

import com.google.firebase.auth.FirebaseUser

/**
 * Email-verification gate for the writes the Phase 0 rules protect:
 * creating a store, creating the Kasebo_Users record, and claiming an
 * employee invite. Existing store members' day-to-day work is not gated here.
 *
 * Flow: reload the user so [FirebaseUser.isEmailVerified] is current; if
 * verified, force-refresh the ID token so the email_verified claim the rules
 * read is current too, then continue. If not verified, (re)send the
 * verification email and fail with Arabic instructions: pressing the same
 * button again with the same email/password re-sends the link before
 * verification and completes the operation after verification.
 */
object EmailVerification {

    fun ensureVerified(
        user: FirebaseUser,
        onVerified: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        user.reload().addOnCompleteListener { reloadTask ->
            if (!reloadTask.isSuccessful) {
                onFailure("تعذر التحقق من حالة البريد الإلكتروني. تأكد من الاتصال وحاول مجددًا.")
                return@addOnCompleteListener
            }
            if (user.isEmailVerified) {
                // The rules read the email_verified claim from the ID token,
                // which can lag behind the account state; force a refresh
                // before the protected write.
                user.getIdToken(true).addOnCompleteListener { tokenTask ->
                    if (tokenTask.isSuccessful) {
                        onVerified()
                    } else {
                        onFailure("تم تحقق البريد، لكن تعذر تحديث جلسة الحساب. حاول مجددًا بعد لحظات.")
                    }
                }
                return@addOnCompleteListener
            }
            val email = user.email.orEmpty()
            user.sendEmailVerification().addOnCompleteListener { sendTask ->
                if (sendTask.isSuccessful) {
                    onFailure(
                        "أرسلنا رابط تحقق إلى $email. افتح الرابط في بريدك، ثم اضغط الزر نفسه مجددًا " +
                            "بنفس البريد وكلمة السر لإكمال العملية. لإعادة إرسال الرابط اضغط الزر مجددًا قبل التحقق."
                    )
                } else {
                    onFailure(
                        "بريدك غير موثّق بعد، وتعذر إرسال رابط التحقق الآن. " +
                            "حاول مجددًا بعد لحظات بنفس البريد وكلمة السر."
                    )
                }
            }
        }
    }
}
