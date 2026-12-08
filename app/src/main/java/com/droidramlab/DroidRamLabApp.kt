package com.droidramlab

import android.app.Application
import com.droidramlab.capability.DeviceCapabilityDetector
import com.droidramlab.data.db.AppDatabase
import com.droidramlab.data.repo.ImageRepositoryImpl
import com.droidramlab.data.repo.InstanceRepositoryImpl
import com.droidramlab.data.repo.SnapshotRepositoryImpl
import com.droidramlab.domain.repo.ImageRepository
import com.droidramlab.domain.repo.InstanceRepository
import com.droidramlab.domain.repo.SnapshotRepository
import com.droidramlab.domain.usecase.CreateInstanceUseCase
import com.droidramlab.domain.usecase.DeleteInstanceUseCase
import com.droidramlab.domain.usecase.ImportImageUseCase
import com.droidramlab.domain.usecase.StartInstanceUseCase
import com.droidramlab.domain.usecase.StopInstanceUseCase
import com.droidramlab.runtime.VirtualRuntime

/**
 * Точка сборки зависимостей (без DI-фреймворка — в MVP намеренно просто).
 */
class DroidRamLabApp : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var capabilityDetector: DeviceCapabilityDetector
        private set
    lateinit var virtualRuntime: VirtualRuntime
        private set

    lateinit var instanceRepository: InstanceRepository
        private set
    lateinit var imageRepository: ImageRepository
        private set
    lateinit var snapshotRepository: SnapshotRepository
        private set

    lateinit var createInstance: CreateInstanceUseCase
        private set
    lateinit var deleteInstance: DeleteInstanceUseCase
        private set
    lateinit var importImage: ImportImageUseCase
        private set
    lateinit var startInstance: StartInstanceUseCase
        private set
    lateinit var stopInstance: StopInstanceUseCase
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.get(this)
        capabilityDetector = DeviceCapabilityDetector(this)
        capabilityDetector.refresh()   // честный детект при старте

        instanceRepository = InstanceRepositoryImpl(database)
        imageRepository = ImageRepositoryImpl(database)
        snapshotRepository = SnapshotRepositoryImpl(database)

        virtualRuntime = com.droidramlab.runtime.RuntimeFactory.create(
            filesRoot = filesDir,
            detector = capabilityDetector,
        )

        createInstance = CreateInstanceUseCase(instanceRepository, imageRepository)
        deleteInstance = DeleteInstanceUseCase(instanceRepository, snapshotRepository)
        importImage = ImportImageUseCase(imageRepository, capabilityDetector)
        startInstance = StartInstanceUseCase(instanceRepository, virtualRuntime, capabilityDetector)
        stopInstance = StopInstanceUseCase(instanceRepository, virtualRuntime)
    }
}
