package com.example.bookstoremanager.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Transaction
import java.security.MessageDigest
import java.util.UUID

/**
 * Authentication/session boundary.
 *
 * Security rules, not the client, are the authority for store ownership and roles.
 * The store code is only a locator; it is never treated as a credential.
 */
class AuthManager(private val context: Context) {

    private val dbRef = FirebaseDatabase.getInstance().reference
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    fun generateUniqueStoreCode(): String {
        // 48 bits of random UUID material is sufficient for a non-credential locator.
        return "KSB-" + UUID.randomUUID().toString().replace("-", "").take(12).uppercase()
    }

    fun registerNewStore(
        email: String,
        pass: String,
        onSuccess: (storeCode: String) -> Unit,
        onFailure: (errorMessage: String) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || pass.length < 6) {
            onFailure("البريد الإلكتروني أو كلمة المرور غير صالحة.")
            return
        }

        // Phase 0: the rules require a verified email before the store and
        // Kasebo_Users records can be created. A new account is therefore
        // created first, sent a verification link, and the store write only
        // happens on a later attempt (same email/password) once the email is
        // verified. Pressing the button again re-sends the link before
        // verification and completes registration after it.
        auth.createUserWithEmailAndPassword(cleanEmail, pass)
            .addOnCompleteListener { task ->
                when {
                    task.isSuccessful -> continueStoreRegistration(cleanEmail, onSuccess, onFailure)
                    task.exception is FirebaseAuthUserCollisionException -> {
                        // Account already exists: this is the resume path after
                        // email verification (or an existing account). Signing
                        // in requires the correct password.
                        auth.signInWithEmailAndPassword(cleanEmail, pass)
                            .addOnCompleteListener { signInTask ->
                                if (signInTask.isSuccessful) {
                                    continueStoreRegistration(cleanEmail, onSuccess, onFailure)
                                } else {
                                    onFailure("هذا البريد مسجل بالفعل. تأكد من كلمة السر، ثم حاول مجددًا لإكمال إنشاء المتجر بعد تحقق البريد.")
                                }
                            }
                    }
                    else -> onFailure(task.exception?.message ?: "فشل إنشاء الحساب.")
                }
            }
    }

    private fun continueStoreRegistration(
        cleanEmail: String,
        onSuccess: (storeCode: String) -> Unit,
        onFailure: (errorMessage: String) -> Unit
    ) {
        val user = auth.currentUser
        val uid = user?.uid
        if (user == null || uid.isNullOrBlank()) {
            auth.signOut()
            onFailure("تعذر تحديد هوية الحساب الجديد.")
            return
        }

        EmailVerification.ensureVerified(
            user,
            onVerified = {
                // Never overwrite an existing account's store pointer: an
                // account that already has a Kasebo_Users record belongs to
                // a store and should sign in instead. Only a confirmed
                // absent record may create a new store; a transient read
                // failure must abort, because treating it as "no record"
                // could orphan an existing owner's store.
                dbRef.child("Kasebo_Users").child(uid).get()
                    .addOnSuccessListener { existing ->
                        if (existing.exists()) {
                            auth.signOut()
                            onFailure("لديك حساب مرتبط بمتجر بالفعل. سجّل الدخول بدل إنشاء متجر جديد.")
                        } else {
                            createStoreRecords(cleanEmail, uid, onSuccess, onFailure)
                        }
                    }
                    .addOnFailureListener {
                        auth.signOut()
                        onFailure("تعذر التحقق من حسابك الحالي، فلم يُنشأ متجر جديد. تحقق من الاتصال وحاول مجددًا بنفس البريد وكلمة السر.")
                    }
            },
            onFailure = { message ->
                // No local session until the store record exists.
                auth.signOut()
                onFailure(message)
            }
        )
    }

    private fun createStoreRecords(
        cleanEmail: String,
        uid: String,
        onSuccess: (storeCode: String) -> Unit,
        onFailure: (errorMessage: String) -> Unit
    ) {
        val generatedStoreCode = generateUniqueStoreCode()

        val userData = hashMapOf<String, Any>(
            "email" to cleanEmail,
            "storeCode" to generatedStoreCode,
            "uid" to uid,
            "createdTimestamp" to System.currentTimeMillis()
        )

        val storeData = hashMapOf<String, Any>(
            "storeUserEmail" to cleanEmail,
            "storeCode" to generatedStoreCode,
            "ownerUid" to uid,
            "createdTimestamp" to System.currentTimeMillis()
        )

        // Atomic multi-location write: no orphan user/store pair.
        val updates = hashMapOf<String, Any>(
            "Kasebo_Users/$uid" to userData,
            "Kasebo_Stores/$generatedStoreCode" to storeData
        )

        dbRef.updateChildren(updates)
            .addOnSuccessListener {
                SessionStore.save(context, generatedStoreCode, uid, "Admin")
                onSuccess(generatedStoreCode)
            }
            .addOnFailureListener { e ->
                // The Firebase Auth account remains valid, but we do not create
                // a local session when the store record was not created.
                auth.signOut()
                onFailure(e.message ?: "تعذر إنشاء بيانات المتجر.")
            }
    }

    fun loginStore(
        email: String,
        pass: String,
        onSuccess: (storeCode: String) -> Unit,
        onFailure: (errorMessage: String) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || pass.isBlank()) {
            onFailure("يرجى إدخال البريد الإلكتروني وكلمة السر.")
            return
        }

        auth.signInWithEmailAndPassword(cleanEmail, pass)
            .addOnCompleteListener { authTask ->
                if (!authTask.isSuccessful) {
                    onFailure("البريد الإلكتروني أو كلمة المرور غير صحيحة.")
                    return@addOnCompleteListener
                }
                val uid = auth.currentUser?.uid
                if (uid.isNullOrBlank()) {
                    auth.signOut()
                    onFailure("تعذر تحديد هوية الحساب.")
                    return@addOnCompleteListener
                }
                loadUserRoleAndStore(uid, cleanEmail, onSuccess, onFailure)
            }
    }

    private fun loadUserRoleAndStore(
        uid: String,
        email: String,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val userRef = dbRef.child("Kasebo_Users").child(uid)
        userRef.get().addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                val storeCode = snapshot.child("storeCode").getValue(String::class.java).orEmpty()
                if (storeCode.isBlank()) {
                    auth.signOut(); onFailure("حسابك غير مكتمل بعد. إن كنت تنشئ متجرًا فاضغط «إنشاء متجر جديد» بنفس البريد وكلمة السر بعد تحقق البريد، وإن كنت موظفًا فاضغط «الانضمام إلى متجر» وأدخل رمز الدعوة."); return@addOnSuccessListener
                }
                finishRoleAwareLogin(uid, email, storeCode, onSuccess, onFailure)
                return@addOnSuccessListener
            }

            val legacyKey = email.lowercase().replace(".", "_").replace("@", "_")
            dbRef.child("Kasebo_Users").child(legacyKey).get()
                .addOnSuccessListener { legacy ->
                    val legacyUid = legacy.child("uid").getValue(String::class.java)
                    val legacyStore = legacy.child("storeCode").getValue(String::class.java).orEmpty()
                    if (!legacy.exists() || legacyUid != uid || legacyStore.isBlank()) {
                        auth.signOut(); onFailure("حسابك غير مكتمل بعد. إن كنت تنشئ متجرًا فاضغط «إنشاء متجر جديد» بنفس البريد وكلمة السر بعد تحقق البريد، وإن كنت موظفًا فاضغط «الانضمام إلى متجر» وأدخل رمز الدعوة."); return@addOnSuccessListener
                    }
                    val migrated = hashMapOf<String, Any>(
                        "email" to email, "storeCode" to legacyStore, "uid" to uid,
                        "createdTimestamp" to (legacy.child("createdTimestamp").value ?: System.currentTimeMillis()),
                        "role" to "owner"
                    )
                    userRef.setValue(migrated).addOnSuccessListener {
                        finishRoleAwareLogin(uid, email, legacyStore, onSuccess, onFailure)
                    }.addOnFailureListener {
                        // Existing owners must not be locked out of day-to-day
                        // work because the one-time record migration was
                        // denied (Phase 0 requires a verified email to create
                        // the Kasebo_Users record). Continue the login; the
                        // migration can complete on a later verified login.
                        finishRoleAwareLogin(uid, email, legacyStore, onSuccess, onFailure)
                    }
                }
                .addOnFailureListener { auth.signOut(); onFailure("فشل الاتصال ببيانات الحساب.") }
        }.addOnFailureListener { auth.signOut(); onFailure("فشل الاتصال ببيانات الحساب.") }
    }

    private fun finishRoleAwareLogin(
        uid: String,
        email: String,
        storeCode: String,
        onSuccess: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val storeRef = dbRef.child("Kasebo_Stores").child(storeCode)
        storeRef.child("ownerUid").get().addOnSuccessListener { ownerSnapshot ->
            val ownerUid = ownerSnapshot.getValue(String::class.java).orEmpty()
            if (ownerUid == uid) {
                SessionStore.save(context, storeCode, uid, "Admin")
                onSuccess(storeCode)
                return@addOnSuccessListener
            }
            storeRef.child("members").child(uid).get().addOnSuccessListener { member ->
                if (!member.exists()) {
                    auth.signOut(); onFailure("هذا الحساب غير مرتبط بمتجر أو تم تعطيل عضويته."); return@addOnSuccessListener
                }
                val active = member.child("active").getValue(Boolean::class.java) ?: false
                if (!active) { auth.signOut(); onFailure("تم تعطيل حساب الموظف من هذا المتجر."); return@addOnSuccessListener }
                val role = member.child("role").getValue(String::class.java).orEmpty().lowercase()
                val sessionRole = when (role) { "admin" -> "Admin"; "cashier" -> "Cashier"; else -> "" }
                if (sessionRole.isBlank()) { auth.signOut(); onFailure("دور المستخدم غير صالح."); return@addOnSuccessListener }
                val memberEmail = member.child("email").getValue(String::class.java).orEmpty()
                if (memberEmail.isNotBlank() && !memberEmail.equals(email, ignoreCase = true)) {
                    auth.signOut(); onFailure("بيانات هوية الموظف غير متطابقة."); return@addOnSuccessListener
                }
                SessionStore.save(context, storeCode, uid, sessionRole)
                onSuccess(storeCode)
            }.addOnFailureListener { auth.signOut(); onFailure("تعذر التحقق من صلاحيات الموظف.") }
        }.addOnFailureListener { auth.signOut(); onFailure("تعذر التحقق من المتجر.") }
    }

    private val employeeAuthService: EmployeeAuthService by lazy { EmployeeAuthService(context) }

    data class EmployeeInvite(
        val token: String,
        val storeId: String,
        val email: String,
        val role: String,
        val displayName: String,
        val createdAt: Long,
        val expiresAt: Long,
        val status: String
    )

    fun createEmployeeInvite(storeCode: String, email: String, role: String, displayName: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) =
        employeeAuthService.createEmployeeInvite(storeCode, email, role, displayName, onSuccess, onFailure)

    fun getEmployeeInvites(storeCode: String, onSuccess: (List<EmployeeInvite>) -> Unit, onFailure: (String) -> Unit) =
        employeeAuthService.getEmployeeInvites(storeCode, onSuccess, onFailure)

    fun deleteEmployeeAndInvite(storeCode: String, inviteToken: String, email: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) =
        employeeAuthService.deleteEmployeeAndInvite(storeCode, inviteToken, email, onSuccess, onFailure)

    fun registerEmployeeWithInvite(email: String, pass: String, inviteToken: String, onSuccess: (String) -> Unit, onFailure: (String) -> Unit) =
        employeeAuthService.registerEmployeeWithInvite(email, pass, inviteToken, onSuccess, onFailure)

    fun validateSession(storeCode: String, onValid: () -> Unit, onInvalid: () -> Unit) {
        val uid = auth.currentUser?.uid
        val cleanStoreCode = storeCode.trim()
        if (uid.isNullOrBlank() || cleanStoreCode.isBlank()) { onInvalid(); return }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val online = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val network = cm?.activeNetwork
            val caps = network?.let { cm.getNetworkCapabilities(it) }
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            @Suppress("DEPRECATION")
            cm?.activeNetworkInfo?.isConnected == true
        }

        if (!online) {
            if (SessionStore.uid(context) == uid && SessionStore.storeId(context) == cleanStoreCode) onValid() else onInvalid()
            return
        }

        val storeRef = dbRef.child("Kasebo_Stores").child(cleanStoreCode)
        storeRef.child("ownerUid").get().addOnSuccessListener { ownerSnapshot ->
            if (ownerSnapshot.getValue(String::class.java) == uid) { onValid(); return@addOnSuccessListener }
            storeRef.child("members").child(uid).get().addOnSuccessListener { member ->
                val active = member.child("active").getValue(Boolean::class.java) ?: false
                val role = member.child("role").getValue(String::class.java).orEmpty().lowercase()
                val validRole = role == "admin" || role == "cashier"
                if (member.exists() && active && validRole) onValid() else onInvalid()
            }.addOnFailureListener { onInvalid() }
        }.addOnFailureListener { onInvalid() }
    }

    fun logout() {
        auth.signOut()
        SessionStore.clear(context)
    }
}
