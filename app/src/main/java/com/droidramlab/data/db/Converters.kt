package com.droidramlab.data.db

import androidx.room.TypeConverter
import com.droidramlab.domain.model.BootMode
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.domain.model.ImageKind
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.domain.model.NetworkMode
import com.droidramlab.domain.model.RiskLevel
import com.droidramlab.domain.model.SnapshotKind
import com.droidramlab.domain.model.StorageMode
import com.droidramlab.domain.model.ValidationStatus

class Converters {
    @TypeConverter fun instanceStateToString(v: InstanceState) = v.name
    @TypeConverter fun stringToInstanceState(v: String) = InstanceState.valueOf(v)

    @TypeConverter fun storageModeToString(v: StorageMode) = v.name
    @TypeConverter fun stringToStorageMode(v: String) = StorageMode.valueOf(v)

    @TypeConverter fun bootModeToString(v: BootMode) = v.name
    @TypeConverter fun stringToBootMode(v: String) = BootMode.valueOf(v)

    @TypeConverter fun networkModeToString(v: NetworkMode) = v.name
    @TypeConverter fun stringToNetworkMode(v: String) = NetworkMode.valueOf(v)

    @TypeConverter fun imageKindToString(v: ImageKind) = v.name
    @TypeConverter fun stringToImageKind(v: String) = ImageKind.valueOf(v)

    @TypeConverter fun validationToString(v: ValidationStatus) = v.name
    @TypeConverter fun stringToValidation(v: String) = ValidationStatus.valueOf(v)

    @TypeConverter fun snapshotKindToString(v: SnapshotKind) = v.name
    @TypeConverter fun stringToSnapshotKind(v: String) = SnapshotKind.valueOf(v)

    @TypeConverter fun riskToString(v: RiskLevel) = v.name
    @TypeConverter fun stringToRisk(v: String) = RiskLevel.valueOf(v)

    @TypeConverter fun capabilityToString(v: CapabilityLevel) = v.name
    @TypeConverter fun stringToCapability(v: String) = CapabilityLevel.valueOf(v)
}
