# Схема данных Droid RAM Lab

## 1. Room (SQLite) — метаданные

Все таблицы в `AppDatabase` (`com.droidramlab.data.db`), schema version 1.

### instance
| Поле | Тип | Описание |
|---|---|---|
| id | TEXT PK (uuid) | |
| name | TEXT | отображаемое имя |
| apiLevel | INT | Android API гостя |
| abi | TEXT | arm64-v8a / x86_64 |
| ramMb | INT | выделенная RAM |
| cpuCores | INT | |
| dpi | INT | |
| resolution | TEXT | напр. "1080x2400" |
| diskSizeMb | INT | |
| imageType | TEXT | ZIP/RAW/QCOW2/SPARSE/CLONED |
| imageId | TEXT FK → image | |
| storageMode | TEXT | RAM / PERSISTENT / HYBRID |
| state | TEXT | CREATED/BOOTING/RUNNING/PAUSED/STOPPED/ERROR |
| bootProfileId | TEXT FK → bootProfile | |
| networkMode | TEXT | NAT / OFF |
| isolationFlag | INT | 1 = гость без доступа к сети |
| createdAt | INTEGER | epoch ms |

### image
| Поле | Тип | Описание |
|---|---|---|
| id | TEXT PK | |
| kind | TEXT | ROM_ZIP / RAW_IMG / QCOW2 / SPARSE / CLONED_SYSTEM |
| path | TEXT | путь к файлу в files/import или files/instances |
| sha256 | TEXT | контрольная сумма |
| sizeBytes | INTEGER | |
| source | TEXT | "user-pick" / "clone-device" / "instance-export" |
| validationStatus | TEXT | PENDING / OK / FAILED |
| validationError | TEXT? | причина отказа |
| importedAt | INTEGER | |

### snapshot
| Поле | Тип | Описание |
|---|---|---|
| id | TEXT PK | |
| instanceId | TEXT FK | |
| kind | TEXT | RAM / DISK / BOTH |
| path | TEXT | каталог снимка |
| sizeBytes | INTEGER | |
| parentSnapshotId | TEXT? | цепочка COW |
| createdAt | INTEGER | |
| note | TEXT? | |

### bootProfile
| Поле | Тип | Описание |
|---|---|---|
| id | TEXT PK | |
| instanceId | TEXT FK | |
| mode | TEXT | NORMAL / RECOVERY / FASTBOOT / DOWNLOAD |
| kernelArgs | TEXT? | дополнительные аргументы |
| firmwarePath | TEXT? | |
| lastBootedAt | INTEGER? | |

### fileOperation
| Поле | Тип | Описание |
|---|---|---|
| id | TEXT PK | |
| instanceId | TEXT FK | |
| opType | TEXT | COPY / MOVE / DELETE / RENAME / MKDIR / CHMOD / IMPORT / EXPORT |
| path | TEXT | |
| targetPath | TEXT? | |
| status | TEXT | PENDING / DONE / FAILED |
| confirmed | INT | прошло ли подтверждение |
| snapshotIdBefore | TEXT? | снимок перед опасной операцией |
| createdAt | INTEGER | |

### auditEvent
| Поле | Тип | Описание |
|---|---|---|
| id | TEXT PK | |
| ts | INTEGER | |
| actor | TEXT | USER / SYSTEM |
| action | TEXT | CREATE_INSTANCE / DELETE / REBOOT_HOST / SNAPSHOT / ... |
| target | TEXT | id/путь |
| riskLevel | TEXT | LOW / HIGH |
| detailJson | TEXT | |
| acknowledged | INT | |

### deviceCapability
| Поле | Тип | Описание |
|---|---|---|
| key | TEXT PK | kvm / avf / qemu_tcg / root / adb_tcp / shizuku / free_ram / abi / thermal |
| level | TEXT | READY / REQUIRES_ROOT / REQUIRES_ADB / REQUIRES_AVF / GUIDE_ONLY / UNAVAILABLE |
| reason | TEXT | человекочитаемое «почему» |
| detail | TEXT? | техническая деталь (напр. errno) |
| checkedAt | INTEGER | |

### scenarioRun (автоматизация)
| Поле | Тип | Описание |
|---|---|---|
| id | TEXT PK | |
| name | TEXT | «создать → импортировать → загрузить → снимок» |
| stepsJson | TEXT | упорядоченные шаги |
| schedule | TEXT? | null = запустить вручную; позже — cron (Later) |
| lastRunAt | INTEGER? | |
| lastStatus | TEXT? | |

## 2. Файловая схема (files/ внутри app-specific storage)

```
files/
├── instances/<instanceId>/
│   ├── disk.qcow2            # persistent-диск (или raw)
│   ├── ram.staging           # staging RAM-режима (стирается при stop)
│   ├── config.json           # экспортируемая конфигурация + sha256
│   └── console.log
├── snapshots/<snapshotId>/   # qcow2-оверлей или tar+list RAM-состояния
├── import/<sha256>/          # распакованный/исходный импорт
├── audit/audit-YYYYMM.ndjson # локальный аудит (дубль таблицы, для экспорта)
└── trash/<opId>/             # корзина файлового менеджера (TTL 7 дней)
```

## 3. Правила целостности

- Каждое изменение `Instance.state` — транзакция Room + запись `AuditEvent` при HIGH risk.
- Удаление экземпляра каскадом: snapshots, bootProfiles, fileOperations; образы — в trash.
- RAM-режим: при `STOP` без снимка — `ram.staging` удаляется физически (unlink),
  операция фиксируется в auditEvent.
- Импорт: sha256 считается до распаковки; несовпадение → `validationStatus=FAILED`
  и понятная ошибка в UI.
