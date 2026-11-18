package core

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_session")
