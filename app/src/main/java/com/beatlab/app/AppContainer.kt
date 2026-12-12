package com.beatlab.app

import android.content.Context
import com.beatlab.app.audio.EngineController
import com.beatlab.app.data.MissionRepository
import com.beatlab.app.data.ProgressRepository
import com.beatlab.app.data.ProjectRepository
import com.beatlab.app.data.SoundLibrary
import com.beatlab.app.model.Project
import kotlinx.coroutines.flow.MutableStateFlow

/** Manual dependency container (Hilt can replace this later). */
class AppContainer(context: Context) {
    val projects = ProjectRepository(context)
    val missions = MissionRepository(context)
    val progress = ProgressRepository(context)
    val library = SoundLibrary(context)
    val engine = EngineController()

    /** The project open in the studio, read by mission checks. */
    val currentProject = MutableStateFlow<Project?>(null)
}
