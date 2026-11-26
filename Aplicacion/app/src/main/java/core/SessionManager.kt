package core
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore


private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_session")

class SessionManager (private val context: Context) {

    companion object {
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")

        val DARK_MODE = booleanPreferencesKey("dark_mode")
    }
    val isLoggedIn: Flow<Boolean> = context.dataStore.data.map { preferences -> preferences[IS_LOGGED_IN] ?: false }
    val userId: Flow<String> = context.dataStore.data.map { preferences -> preferences[USER_ID] ?: "" }
    val userName: Flow<String> = context.dataStore.data.map { preferences -> preferences[USER_NAME] ?: "" }
    val darkMode: Flow<Boolean> = context.dataStore.data.map { preferences -> preferences[DARK_MODE] ?: false }

    suspend fun saveSession(
        userId: String,
        userName: String,
    ){
        context.dataStore.edit { preferences ->
            preferences[USER_ID] = userId
            preferences[USER_NAME] = userName
            preferences[IS_LOGGED_IN] = true
        }
    }

suspend fun logout(){
    context.dataStore.edit { preferences ->
        preferences.clear()
        }
    }

    suspend fun setDarkMode(isDarkMode: Boolean){
        context.dataStore.edit { preferences ->
            preferences[DARK_MODE] = isDarkMode
        }
    }
}

