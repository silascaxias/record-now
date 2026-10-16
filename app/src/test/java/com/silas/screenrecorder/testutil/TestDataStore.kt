package com.silas.screenrecorder.testutil

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.test.TestScope
import org.junit.rules.TemporaryFolder

/** A real Preferences DataStore backed by a throw-away file, living as long as the test. */
fun TestScope.testDataStore(folder: TemporaryFolder): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        scope = backgroundScope,
        produceFile = { folder.newFile("settings_${System.nanoTime()}.preferences_pb") },
    )
