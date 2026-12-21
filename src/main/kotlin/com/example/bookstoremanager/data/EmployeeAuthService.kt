package com.example.bookstoremanager.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.Transaction
import java.security.MessageDigest
import java.util.UUID

/** Employee invitation/account workflow isolated from the core authentication boundary. */
class EmployeeAuthService(private val context: Context) {

    companion object {
        // Phase 0 decision: invites are valid for 48 hours. The rules cap
        // newly created invites at 48h (+5m clock skew), so every creation
        // path must use this same lifetime.
        const val INVITE_TTL_MS: Long = 48L * 60L * 60L * 1000L
    }

    private val dbRef = FirebaseDatabase.getInstance().reference
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    fun createEmployeeInvite(
        storeCode: String,
        email: String,
        role: String,
        displayName: String,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val uid = auth.currentUser?.uid
        val cleanEmail = email.trim().lowercase()
        val normalizedRole = role.lowercase()
        if (uid.isNullOrBlank() || storeCode.isBlank()) { onFailure("الجلسة غير صالحة."); return }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) { onFailure("البريد الإلكتروني غير صالح."); return }
        if (normalizedRole != "admin" && normalizedRole != "cashier") { onFailure("الدور يجب أن يكون مديرًا أو كاشيرًا."); return }
        val token = (UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "")).take(24).uppercase()
        val now = System.currentTimeMillis()
        val emailKey = emailIndexKey(cleanEmail)
        val storeRef = dbRef.child("Kasebo_Stores").child(storeCode)
        val indexRef = storeRef.child("employeeInviteIndex").child(emailKey)
        val inviteRef = storeRef.child("employeeInvites").child(token)
        val invite = hashMapOf<String, Any>(
            "storeId" to storeCode, "email" to cleanEmail, "emailKey" to emailKey, "role" to normalizedRole,
            "displayName" to displayName.trim(), "createdBy" to uid, "createdAt" to now,
            "expiresAt" to (now + INVITE_TTL_MS), "status" to "pending"
        )

        // Reserve the normalized email atomically first. This guarantees that one email
        // can have only one invitation in this store, even if two devices create invites
        // at the same time. The reservation is released if the invite write fails.
        indexRef.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: com.google.firebase.database.MutableData): Transaction.Result {
                if (currentData.value != null) return Transaction.abort()
                currentData.value = hashMapOf<String, Any>(
                    "token" to token, "email" to cleanEmail, "status" to "pending",
                    "createdBy" to uid, "createdAt" to now
                )
                return Transaction.success(currentData)
            }

            override fun onComplete(error: com.google.firebase.database.DatabaseError?, committed: Boolean, snapshot: com.google.firebase.database.DataSnapshot?) {
                if (error != null) {
                    onFailure("تعذر إنشاء الدعوة: ${error.message}")
                    return
                }
                if (!committed) {
                    onFailure("يوجد بالفعل رمز دعوة لهذا البريد الإلكتروني. استخدم الرمز المحفوظ أو انتظر انتهاء/إتمام الدعوة الحالية.")
                    return
                }
                val globalInviteRef = dbRef.child("Kasebo_InviteIndex").child(token)
                // The global index is readable before authentication. Keep it minimal:
                // token lookup needs only the store id, email fingerprint and lifecycle state.
                // Role/email remain inside the protected store invitation.
                val globalInvite = hashMapOf<String, Any>(
                    "storeId" to storeCode,
                    "emailKey" to emailKey,
                    "status" to "pending",
                    "expiresAt" to (now + INVITE_TTL_MS)
                )
                val createUpdates = hashMapOf<String, Any>(
                    "Kasebo_Stores/$storeCode/employeeInvites/$token" to invite,
                    "Kasebo_InviteIndex/$token" to globalInvite
                )
                dbRef.updateChildren(createUpdates)
                    .addOnSuccessListener { onSuccess(token) }
                    .addOnFailureListener {
                        indexRef.get().addOnSuccessListener { current ->
                            if (current.child("token").getValue(String::class.java) == token) indexRef.removeValue()
                        }
                        globalInviteRef.removeValue()
                        inviteRef.removeValue()
                        onFailure(it.message ?: "تعذر إنشاء دعوة الموظف.")
                    }
            }
        })
    }

    private fun emailIndexKey(email: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(email.trim().lowercase().toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }


    fun getEmployeeInvites(
        storeCode: String,
        onSuccess: (List<AuthManager.EmployeeInvite>) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || storeCode.isBlank()) {
            onFailure("الجلسة غير صالحة.")
            return
        }
        val invitesRef = dbRef.child("Kasebo_Stores").child(storeCode).child("employeeInvites")
        val invitesTask = if (SessionStore.hasRole(context, "Admin")) {
            invitesRef.get()
        } else {
            invitesRef.orderByChild("createdBy").equalTo(uid).get()
        }
        invitesTask.addOnSuccessListener { snapshot ->
                val invites = snapshot.children.mapNotNull { child ->
                    val token = child.key.orEmpty()
                    if (token.isBlank()) return@mapNotNull null
                    AuthManager.EmployeeInvite(
                        token = token,
                        storeId = child.child("storeId").getValue(String::class.java).orEmpty(),
                        email = child.child("email").getValue(String::class.java).orEmpty(),
                        role = child.child("role").getValue(String::class.java).orEmpty(),
                        displayName = child.child("displayName").getValue(String::class.java).orEmpty(),
                        createdAt = child.child("createdAt").getValue(Long::class.java) ?: 0L,
                        expiresAt = child.child("expiresAt").getValue(Long::class.java) ?: 0L,
                        status = child.child("status").getValue(String::class.java).orEmpty()
                    )
                }.sortedByDescending { it.createdAt }
                onSuccess(invites)
            }
            .addOnFailureListener { onFailure(it.message ?: "تعذر تحميل دعوات الموظفين.") }
    }

    fun deleteEmployeeAndInvite(
        storeCode: String,
        inviteToken: String,
        email: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || storeCode.isBlank()) {
            onFailure("الجلسة غير صالحة.")
            return
        }
        if (!SessionStore.hasRole(context, "Admin") && !SessionStore.hasRole(context, "Owner")) {
            onFailure("لا تملك صلاحية حذف الموظف.")
            return
        }
        val storeRef = dbRef.child("Kasebo_Stores").child(storeCode)
        fun removeForInvite(token: String, invite: com.google.firebase.database.DataSnapshot?) {
            if (token.isBlank()) { onSuccess(); return }
            val claimedUid = invite?.child("claimedUid")?.getValue(String::class.java).orEmpty()
            val inviteEmail = invite?.child("email")?.getValue(String::class.java).orEmpty().ifBlank { email.trim().lowercase() }
            val emailKey = emailIndexKey(inviteEmail)
            val updates = hashMapOf<String, Any?>(
                "employeeInvites/$token" to null,
                "employeeInviteIndex/$emailKey" to null
            )
            if (claimedUid.isNotBlank()) {
                updates["members/$claimedUid"] = null
            }
            val rootUpdates = hashMapOf<String, Any?>(
                "Kasebo_Stores/$storeCode/employeeInvites/$token" to null,
                "Kasebo_Stores/$storeCode/employeeInviteIndex/$emailKey" to null,
                "Kasebo_InviteIndex/$token" to null
            )
            if (claimedUid.isNotBlank()) rootUpdates["Kasebo_Stores/$storeCode/members/$claimedUid"] = null
            dbRef.updateChildren(rootUpdates).addOnSuccessListener { onSuccess() }
                .addOnFailureListener { onFailure("تعذر حذف الموظف والدعوة: ${it.message ?: "خطأ"}") }
        }

        if (inviteToken.isNotBlank()) {
            storeRef.child("employeeInvites").child(inviteToken.uppercase()).get()
                .addOnSuccessListener { snapshot -> removeForInvite(inviteToken.uppercase(), snapshot) }
                .addOnFailureListener { onFailure("تعذر العثور على دعوة الموظف.") }
        } else if (email.trim().isNotBlank()) {
            val cleanEmail = email.trim().lowercase()
            storeRef.child("employeeInvites").orderByChild("email").equalTo(cleanEmail).get()
                .addOnSuccessListener { snapshot ->
                    val invite = snapshot.children.firstOrNull()
                    if (invite == null) onSuccess()
                    else removeForInvite(invite.key.orEmpty(), invite)
                }
                .addOnFailureListener { onFailure("تعذر البحث عن دعوة الموظف.") }
        } else {
            onSuccess()
        }
    }

    fun registerEmployeeWithInvite(
        email: String,
        pass: String,
        inviteToken: String,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        val token = inviteToken.trim().uppercase()
        if (cleanEmail.isBlank() || pass.length < 6 || token.length < 12) {
            onFailure("البريد أو كلمة السر أو رمز الدعوة غير صالح.")
            return
        }

        // Never scan every store. The invitation token is the lookup key.
        // The global index contains only non-sensitive metadata and no plain email.
        dbRef.child("Kasebo_InviteIndex").child(token).get()
            .addOnSuccessListener { index ->
                if (!index.exists()) { onFailure("رمز الدعوة غير موجود."); return@addOnSuccessListener }
                val storeCode = index.child("storeId").getValue(String::class.java).orEmpty()
                val expectedEmailKey = index.child("emailKey").getValue(String::class.java).orEmpty()
                val expiresAt = index.child("expiresAt").getValue(Long::class.java) ?: 0L
                val status = index.child("status").getValue(String::class.java).orEmpty()
                if (storeCode.isBlank() || status != "pending" || expiresAt < System.currentTimeMillis()) {
                    onFailure("الدعوة منتهية أو مستخدمة.")
                    return@addOnSuccessListener
                }
                if (emailIndexKey(cleanEmail) != expectedEmailKey) {
                    onFailure("البريد الإلكتروني لا يطابق الدعوة.")
                    return@addOnSuccessListener
                }

                // Phase 0: claiming an invite requires a verified email.
                // Create the account (or sign in on the resume path after
                // verification), send/re-send the verification link while
                // unverified, and only write the membership once verified.
                // Pressing the join button again with the same email,
                // password and token re-sends the link before verification
                // and completes the claim after it. Note the 48-hour invite
                // clock keeps running while verification is pending.
                auth.createUserWithEmailAndPassword(cleanEmail, pass).addOnCompleteListener { task ->
                    when {
                        task.isSuccessful ->
                            continueInviteClaim(cleanEmail, token, storeCode, createdNewAccount = true, onSuccess, onFailure)
                        task.exception is FirebaseAuthUserCollisionException -> {
                            auth.signInWithEmailAndPassword(cleanEmail, pass)
                                .addOnCompleteListener { signInTask ->
                                    if (signInTask.isSuccessful) {
                                        continueInviteClaim(cleanEmail, token, storeCode, createdNewAccount = false, onSuccess, onFailure)
                                    } else {
                                        onFailure("هذا البريد مسجل بالفعل. تأكد من كلمة السر، ثم حاول مجددًا لإكمال الانضمام بعد تحقق البريد.")
                                    }
                                }
                        }
                        else -> onFailure(task.exception?.message ?: "فشل إنشاء حساب الموظف.")
                    }
                }
            }
            .addOnFailureListener { onFailure("تعذر قراءة رمز الدعوة.") }
    }

    private fun continueInviteClaim(
        cleanEmail: String,
        token: String,
        storeCode: String,
        createdNewAccount: Boolean,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val user = auth.currentUser
        val newUid = user?.uid
        if (user == null || newUid.isNullOrBlank()) {
            auth.signOut()
            onFailure("تعذر تحديد هوية الموظف.")
            return
        }

        EmailVerification.ensureVerified(
            user,
            onVerified = {
                val inviteRef = dbRef.child("Kasebo_Stores").child(storeCode).child("employeeInvites").child(token)
                inviteRef.get().addOnSuccessListener { invite ->
                    val inviteEmail = invite.child("email").getValue(String::class.java).orEmpty()
                    val inviteRole = invite.child("role").getValue(String::class.java).orEmpty().lowercase()
                    val inviteStatus = invite.child("status").getValue(String::class.java).orEmpty()
                    val inviteExpiry = invite.child("expiresAt").getValue(Long::class.java) ?: 0L
                    if (!invite.exists() || inviteStatus != "pending" || inviteExpiry < System.currentTimeMillis() ||
                        inviteEmail != cleanEmail || inviteRole !in listOf("admin", "cashier")) {
                        // Only an account created by this very attempt is
                        // removed, so the employee can retry with a fresh
                        // invite; a pre-existing account is never deleted.
                        if (createdNewAccount) auth.currentUser?.delete()
                        auth.signOut()
                        onFailure("الدعوة غير صالحة أو تم استخدامها. اطلب دعوة جديدة من صاحب المتجر.")
                        return@addOnSuccessListener
                    }

                    // Never overwrite an existing account's store pointer:
                    // claiming an invite with an account that already owns
                    // or belongs to a store would orphan that store. Check
                    // Kasebo_Users/$uid first; only a confirmed absent
                    // record may be created here.
                    fun performClaim(writeUserRecord: Boolean, writeMemberRecord: Boolean) {
                        val updates = hashMapOf<String, Any>()
                        if (writeUserRecord) {
                            updates["Kasebo_Users/$newUid"] = hashMapOf<String, Any>(
                                "email" to cleanEmail, "storeCode" to storeCode, "uid" to newUid,
                                "role" to inviteRole, "createdTimestamp" to System.currentTimeMillis()
                            )
                        }
                        if (writeMemberRecord) {
                            updates["Kasebo_Stores/$storeCode/members/$newUid"] = hashMapOf<String, Any>(
                                "uid" to newUid, "email" to cleanEmail, "role" to inviteRole,
                                "displayName" to invite.child("displayName").getValue(String::class.java).orEmpty(),
                                "inviteToken" to token, "joinedAt" to System.currentTimeMillis(), "active" to true
                            )
                        }
                        updates["Kasebo_Stores/$storeCode/employeeInvites/$token/status"] = "claimed"
                        updates["Kasebo_Stores/$storeCode/employeeInvites/$token/claimedUid"] = newUid
                        updates["Kasebo_Stores/$storeCode/employeeInvites/$token/claimedAt"] = System.currentTimeMillis()
                        updates["Kasebo_Stores/$storeCode/employeeInviteIndex/${emailIndexKey(cleanEmail)}/status"] = "claimed"
                        updates["Kasebo_Stores/$storeCode/employeeInviteIndex/${emailIndexKey(cleanEmail)}/claimedUid"] = newUid
                        updates["Kasebo_Stores/$storeCode/employeeInviteIndex/${emailIndexKey(cleanEmail)}/claimedAt"] = System.currentTimeMillis()
                        updates["Kasebo_InviteIndex/$token/status"] = "claimed"
                        updates["Kasebo_InviteIndex/$token/claimedUid"] = newUid
                        updates["Kasebo_InviteIndex/$token/claimedAt"] = System.currentTimeMillis()
                        dbRef.updateChildren(updates).addOnSuccessListener {
                            val sessionRole = if (inviteRole == "admin") "Admin" else "Cashier"
                            SessionStore.save(context, storeCode, newUid, sessionRole)
                            onSuccess(storeCode)
                        }.addOnFailureListener {
                            if (createdNewAccount && writeUserRecord) auth.currentUser?.delete()
                            auth.signOut()
                            onFailure("تعذر إكمال ربط الموظف بالمتجر: ${it.message ?: "خطأ"}")
                        }
                    }

                    dbRef.child("Kasebo_Users").child(newUid).get()
                        .addOnSuccessListener { existing ->
                            if (!existing.exists()) {
                                performClaim(writeUserRecord = true, writeMemberRecord = true)
                                return@addOnSuccessListener
                            }
                            val existingStore = existing.child("storeCode").getValue(String::class.java).orEmpty()
                            if (existingStore != storeCode) {
                                auth.signOut()
                                onFailure("هذا الحساب مرتبط بمتجر آخر بالفعل، فلا يمكنه قبول دعوة لمتجر مختلف. سجّل الدخول بحسابك الحالي أو استعمل بريدًا آخر للدعوة.")
                                return@addOnSuccessListener
                            }
                            // Same store: complete idempotently only if this
                            // account is already an active member with the
                            // invited role (e.g. a previous claim partially
                            // completed). Never rewrite its store pointer.
                            dbRef.child("Kasebo_Stores").child(storeCode).child("members").child(newUid).get()
                                .addOnSuccessListener { member ->
                                    val memberActive = member.child("active").getValue(Boolean::class.java) ?: false
                                    val memberRole = member.child("role").getValue(String::class.java).orEmpty().lowercase()
                                    if (member.exists() && memberActive && memberRole == inviteRole) {
                                        performClaim(writeUserRecord = false, writeMemberRecord = false)
                                    } else {
                                        auth.signOut()
                                        onFailure("حسابك مرتبط بهذا المتجر بالفعل بدور أو حالة مختلفة، فلم تُستبدل بياناته. سجّل الدخول بحسابك الحالي أو اطلب من صاحب المتجر مراجعة عضويتك.")
                                    }
                                }
                                .addOnFailureListener {
                                    auth.signOut()
                                    onFailure("تعذر التحقق من عضويتك الحالية، فلم تُغيَّر أي بيانات. تحقق من الاتصال وحاول مجددًا.")
                                }
                        }
                        .addOnFailureListener {
                            // A transient read failure is not proof that no
                            // record exists; abort without writing or
                            // deleting the account so the claim can resume.
                            auth.signOut()
                            onFailure("تعذر التحقق من حسابك الحالي، فلم تُقبل الدعوة ولم تُغيَّر أي بيانات. تحقق من الاتصال وحاول مجددًا بنفس البريد وكلمة السر ورمز الدعوة.")
                        }
                }.addOnFailureListener {
                    if (createdNewAccount) auth.currentUser?.delete()
                    auth.signOut()
                    onFailure("تعذر قراءة بيانات الدعوة.")
                }
            },
            onFailure = { message ->
                // Verification pending: keep the account so the employee can
                // resume with the same email/password/token after verifying.
                auth.signOut()
                onFailure(message)
            }
        )
    }
}
