// ============================================================
// FILE: app/build.gradle.kts
// ============================================================
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.alifa.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.alifa.app"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "AI_ENDPOINT", "\"https://REGION-PROJECT.cloudfunctions.net/alifaAi\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildTypes { release { isMinifyEnabled = true } }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation("androidx.core:core-ktx:1.15.0")

    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
}

// ============================================================
// FILE: build.gradle.kts (project level)
// ============================================================
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.1.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0" apply false
    id("com.google.gms.google-services") version "4.4.2" apply false
}

// ============================================================
// FILE: app/src/main/AndroidManifest.xml
// ============================================================
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.CAMERA" />
    <uses-permission android:name="android.permission.READ_CONTACTS" />
    <uses-permission android:name="android.permission.CALL_PHONE" />
    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />

    <uses-feature android:name="android.hardware.camera" android:required="false" />

    <queries>
        <intent>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent>
        <intent>
            <action android:name="android.speech.RecognitionService" />
        </intent>
        <intent>
            <action android:name="android.intent.action.TTS_SERVICE" />
        </intent>
    </queries>

    <application
        android:allowBackup="false"
        android:label="@string/app_name"
        android:supportsRtl="false"
        android:theme="@android:style/Theme.Material.NoActionBar">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".FloatingOverlayService"
            android:exported="false"
            android:foregroundServiceType="specialUse|microphone">
            <property
                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="floating_assistant_bubble" />
        </service>

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>
    </application>
</manifest>

// ============================================================
// FILE: app/src/main/res/xml/file_paths.xml
// ============================================================
<paths>
    <cache-path name="shared" path="shared/" />
    <cache-path name="camera" path="camera/" />
</paths>

// ============================================================
// FILE: app/src/main/res/values/strings.xml
// ============================================================
<resources>
    <string name="app_name">আলিফা</string>
</resources>

// ============================================================
// FILE: app/src/main/java/com/alifa/app/SessionStore.kt
// ============================================================
package com.alifa.app

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("alifa_session")

class SessionStore(context: Context) {
    private val ctx = context.applicationContext
    private val kName = stringPreferencesKey("name")
    private val kDialect = stringPreferencesKey("dialect")

    val nameFlow: Flow<String> = ctx.dataStore.data.map { it[kName].orEmpty() }
    val dialectFlow: Flow<Dialect> = ctx.dataStore.data.map { Dialect.fromKey(it[kDialect]) }

    suspend fun setName(name: String) { ctx.dataStore.edit { it[kName] = name } }
    suspend fun setDialect(d: Dialect) { ctx.dataStore.edit { it[kDialect] = d.name } }
    suspend fun clear() {
        ctx.dataStore.edit { it.clear() }
        securePrefs.edit().clear().apply()
    }

    private val securePrefs: SharedPreferences by lazy {
        val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            ctx, "alifa_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveToken(token: String) = securePrefs.edit().putString("id_token", token).apply()
    fun token(): String? = securePrefs.getString("id_token", null)
}

// ============================================================
// FILE: app/src/main/java/com/alifa/app/AuthRepository.kt
// ============================================================
package com.alifa.app

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

data class UserProfile(
    val uid: String,
    val email: String,
    val name: String,
    val dialect: Dialect,
    val status: String,
    val strikeCount: Int,
    val lastWarning: String?
)

class AuthRepository(private val context: Context) {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val credentialManager = CredentialManager.create(context)

    val currentUser: FirebaseUser? get() = auth.currentUser

    suspend fun signInWithGoogle(activityContext: Context): FirebaseUser {
        val webClientId = context.getString(
            context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        )
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val cred = credentialManager.getCredential(activityContext, request).credential
        require(
            cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) { "Google অ্যাকাউন্ট পাওয়া যায়নি" }
        val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        return result.user ?: error("সাইন ইন ব্যর্থ")
    }

    suspend fun fetchProfile(user: FirebaseUser): UserProfile {
        val ref = db.collection("users").document(user.uid)
        val snap = try { ref.get(Source.SERVER).await() } catch (e: Exception) { ref.get().await() }
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "email" to (user.email ?: ""),
                    "name" to "",
                    "dialect" to Dialect.DHAKA.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "status" to "active",
                    "strikeCount" to 0
                )
            ).await()
            return UserProfile(user.uid, user.email ?: "", "", Dialect.DHAKA, "active", 0, null)
        }
        return UserProfile(
            uid = user.uid,
            email = snap.getString("email") ?: (user.email ?: ""),
            name = snap.getString("name").orEmpty(),
            dialect = Dialect.fromKey(snap.getString("dialect")),
            status = snap.getString("status") ?: "active",
            strikeCount = (snap.getLong("strikeCount") ?: 0L).toInt(),
            lastWarning = snap.getString("lastWarning")
        )
    }

    suspend fun updateProfile(uid: String, fields: Map<String, Any>) {
        db.collection("users").document(uid).update(fields).await()
    }

    suspend fun isAdmin(user: FirebaseUser): Boolean =
        user.getIdToken(true).await().claims["admin"] == true

    suspend fun signOut() {
        auth.signOut()
        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
    }
}

// ============================================================
// FILE: app/src/main/java/com/alifa/app/AuthViewModel.kt
// ============================================================
package com.alifa.app

import android.app.Application
import android.content.Context
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface AuthState {
    data object Loading : AuthState
    data object NeedsLogin : AuthState
    data object NeedsName : AuthState
    data object Banned : AuthState
    data class Ready(val profile: UserProfile, val isAdmin: Boolean) : AuthState
}

class AuthViewModel(app: Application) : AndroidViewModel(app) {
    val repo = AuthRepository(app)
    val store = SessionStore(app)

    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            if (repo.currentUser == null) { _state.value = AuthState.NeedsLogin; return@launch }
            resolve()
        }
    }

    fun recheck() {
        if (repo.currentUser == null || _state.value is AuthState.Loading) return
        viewModelScope.launch { resolve() }
    }

    private suspend fun resolve() {
        val user = repo.currentUser ?: run { _state.value = AuthState.NeedsLogin; return }
        try {
            val profile = repo.fetchProfile(user)
            if (profile.status == "banned") {
                repo.signOut(); store.clear()
                _state.value = AuthState.Banned
                return
            }
            if (profile.name.isBlank()) { _state.value = AuthState.NeedsName; return }
            store.setName(profile.name)
            store.setDialect(profile.dialect)
            val admin = runCatching { repo.isAdmin(user) }.getOrDefault(false)
            _state.value = AuthState.Ready(profile, admin)
        } catch (e: Exception) {
            _error.value = "সার্ভারে সংযোগ করা যায়নি: ${e.message}"
            _state.value = AuthState.NeedsLogin
        }
    }

    fun signIn(activityContext: Context) {
        viewModelScope.launch {
            _busy.value = true; _error.value = null
            try {
                repo.signInWithGoogle(activityContext)
                resolve()
            } catch (e: GetCredentialCancellationException) {
                _error.value = "সাইন ইন বাতিল করা হয়েছে"
            } catch (e: Exception) {
                _error.value = "সাইন ইন ব্যর্থ: ${e.message}"
            } finally { _busy.value = false }
        }
    }

    fun saveName(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) { _error.value = "নাম লিখতে হবে"; return }
        viewModelScope.launch {
            _busy.value = true; _error.value = null
            try {
                val user = repo.currentUser ?: return@launch
                repo.updateProfile(user.uid, mapOf("name" to clean))
                store.setName(clean)
                resolve()
            } catch (e: Exception) {
                _error.value = "নাম সেভ হয়নি: ${e.message}"
            } finally { _busy.value = false }
        }
    }

    fun setDialect(d: Dialect) {
        viewModelScope.launch {
            store.setDialect(d)
            val user = repo.currentUser ?: return@launch
            runCatching { repo.updateProfile(user.uid, mapOf("dialect" to d.name)) }
            val s = _state.value
            if (s is AuthState.Ready) _state.value = s.copy(profile = s.profile.copy(dialect = d))
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repo.signOut(); store.clear()
            _state.value = AuthState.NeedsLogin
        }
    }

    fun backToLogin() { _state.value = AuthState.NeedsLogin }
}

// ============================================================
// FILE: app/src/main/java/com/alifa/app/AuthScreens.kt
// ============================================================
package com.alifa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

@Composable
fun SplashScreen() {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MechaFace(amplitude = 0f, phase = CallPhase.LISTENING, modifier = Modifier.size(180.dp))
            Spacer(Modifier.height(16.dp))
            Text("আলিফা", style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
fun GoogleAuthScreen(vm: AuthViewModel) {
    val ctx = LocalContext.current
    val busy by vm.busy.collectAsState()
    val err by vm.error.collectAsState()
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MechaFace(amplitude = 0f, phase = CallPhase.LISTENING, modifier = Modifier.size(160.dp))
        Spacer(Modifier.height(24.dp))
        Text("আলিফায় স্বাগতম", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("চালিয়ে যেতে আপনার Gmail দিয়ে সাইন ইন করুন।")
        Spacer(Modifier.height(24.dp))
        Button(onClick = { vm.signIn(ctx) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text("Google দিয়ে সাইন ইন")
        }
        err?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun NameOnboardingScreen(vm: AuthViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    val busy by vm.busy.collectAsState()
    val err by vm.error.collectAsState()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("আপনার নাম কী?", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text("নাম না দিলে অ্যাপে ঢোকা যাবে না।")
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("আপনার নাম") }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { vm.saveName(name) },
            enabled = name.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("চালিয়ে যান") }
        err?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = { vm.signOut() }) { Text("অন্য অ্যাকাউন্টে সাইন ইন") }
    }
}

@Composable
fun BannedScreen(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("অ্যাকাউন্ট নিষিদ্ধ", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier
