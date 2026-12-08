# Droid RAM Lab

**Менеджер локальных виртуальных Android-сред для продвинутого пользователя.**
«Лаборатория Android в кармане»: несколько экземпляров Android разных версий/ABI,
запуск преимущественно из оперативной памяти, снимки состояния, импорт системных образов
из текущего телефона, файловый менеджер виртуальных дисков, ADB-консоль и управление
режимами загрузки — там, где это технически возможно.

> **Главное правило честности.** Приложение **не обходит** FRP, блокировки аккаунтов,
> DRM и защиту чужих устройств. Работает только с устройством пользователя и его
> резервными копиями/ROM. Каждая функция явно помечена одним из уровней:
>
> - **[A] MVP без root** — реализуемо в обычном приложении с runtime-разрешениями;
> - **[B] Требует root / unlocked bootloader / ADB / Shizuku / AVF / поддержки производителя**;
> - **[C] Только симуляция UI или пошаговый гид** — когда железо/права не позволяют,
>   приложение честно показывает инструкцию вместо фейкового действия.

---

## 1. Видение продукта

Продвинутый пользователь Android сегодня вынужден выбирать между облаком, эмулятором
на ПК и «песочницами», которые не дают настоящего контроля. Droid RAM Lab переносит
**виртуализацию Android внутрь самого устройства**:

- **Экземпляры (instances)** — независимые виртуальные Android-системы с настройкой
  RAM, CPU, DPI, разрешения, ABI и размера диска.
- **RAM-режим** — система грузится через tmpfs-overlay, всё исчезает после остановки;
  пережить остановку может только явно созданный снимок.
- **Импорт ОС** — из ZIP/OTA/ROM, готовых образов (img/qcow2/sparse), а при root —
  клонирование текущей системы (честно предупреждая о несовместимости HAL).
- **Лабораторные инструменты** — двухпанельный файловый менеджер виртуальных дисков,
  встроенная ADB-консоль, снимки/откат, мониторинг ресурсов, сценарии автоматизации.
- **Честная деградация** — нет AVF/KVM → QEMU TCG с предупреждением о скорости;
  нет root → импорт текущей ОС недоступен; нет ADB/Shizuku → перезагрузка хоста
  превращается в пошаговый гид, а не в пустую кнопку.

**Не входит в продукт (никогда):** обход блокировок чужих устройств, FRP-bypass,
загрузка «чужих» образов с нарушением лицензий, скрытый сбор данных, эксплойты.

---

## 2. Таблица функций: MVP / Later / Требует прав / Только гид

Обозначения: **A** — MVP без root · **B** — требует root/AVF/ADB/Shizuku ·
**C** — только гид/симуляция · **Later** — после MVP.

| Функция | Уровень | MVP | Later | Что требуется / что видит пользователь |
|---|---|---|---|---|
| Создание/удаление экземпляра (имя, API, ABI, RAM, CPU, DPI, диск) | **A** | ✅ | — | Room + файлы образов в app-specific storage |
| Карточки экземпляров: статус, RAM/CPU, Start/Stop/Pause | **A** | ✅ | графики | foreground service, polling метрик |
| RAM-only режим (tmpfs overlay, discard при stop) | **A** | ✅ | — | tmpfs на Android возможен без root? **нет** — см. сноску¹; fallback: overlay в app storage + «wiped on stop» |
| Persistent / hybrid (RAM + snapshot) режимы | **A** | ✅ | — | образ на диске; hybrid = autosnapshot при stop |
| Несколько экземпляров одновременно с лимитами | **A** | ✅ (лимиты RAM/CPU) | — | лимиты накладываются на QEMU, проверка свободной RAM |
| Импорт ROM/OTA/ZIP (выбранный пользователем) | **A** | ✅ | — | распаковка, контрольные суммы, оценка размера |
| Импорт готового образа img/qcow2/sparse | **A** | ✅ | — | валидация заголовков, конвертация sparse→raw |
| «Клонировать текущую систему» (/system, /vendor, boot) | **B** | — | ✅ | **только root**: чтение разделов; предупреждение о HAL и «не гарантирует загрузку» |
| Выбор профиля «как есть» vs «generic AOSP» | **A** | ✅ | — | пост-обработка импорта |
| Прогресс/отмена/журнал ошибок импорта | **A** | ✅ | — | WorkManager + журнал в Room |
| Normal boot виртуального экземпляра | **A/B** | ✅ | — | **A**: QEMU TCG (честное предупреждение о скорости); **B**: AVF/KVM, если устройство поддерживает |
| Recovery / Fastboot / Download **виртуального** экземпляра | **A** | ✅ | ✅ | qemu: `-reboot`/fastboot-энтирити; Download mode — только для эмулируемых профилей (напр. Samsung-профиль — **C** без конкретной реализации) |
| `adb reboot recovery/fastboot/download` **хоста** | **B** | ✅ (с подтверждением) | — | требует ADB (wireless debugging) / Shizuku / root; иначе **C** — гид |
| Файловый менеджер образа: просмотр/копирование/удаление/переименование/chmod | **A** | ✅ | — |挂载 через `debuggerd`-нет; **без root ext4 не монтируется** → читаем образ через libext2fs/sdcardfs-альтернативу², операции через FUSE-нет без root ⇒ в MVP — работа с содержимым через `e2fsprogs`-парсер в userspace (proot-подход) |
| Импорт/экспорт файлов хост ↔ экземпляр | **A** | ✅ | — | content picker → экземпляр через virtio-fs/9p или ADB push |
| Защита системных файлов, корзина/снапшот перед опасной операцией | **A** | ✅ | — | политика подтверждений + autosnapshot |
| Снимок RAM и диска, быстрый rollback, клонирование из снимка | **A** | ✅ | ✅ (дедупликация) | qcow2 backing files / COW-снимки |
| Экспорт/импорт снимка | **A** | ✅ | шифрование | файл + контрольная сумма |
| Встроенная ADB-консоль (logcat, shell, install, push/pull) | **A** | ✅ | — | adb через сокет гостя (`adb connect 127.0.0.1:PORT`) |
| Порт-форвардинг, статус ADB-подключения | **A** | ✅ | — | настройки QEMU user-net hostfwd |
| Графики RAM/CPU/диска/сети | **A** | базовые | ✅ | чтение /proc/stat, netdev, io для процесса QEMU |
| Лимиты ресурсов, предупреждение о перегреве/RAM | **A** | ✅ | thermal API | thermal API Android 10+ без прав |
| Режим «экономия» (меньше ядер/разрешение) | **A** | ✅ | — | применение к конфигу гостя |
| NAT по умолчанию, отключение сети, изоляция | **A** | ✅ | — | QEMU user networking; индикаторы изоляции в UI |
| Проброс портов | **A** | ✅ | — | hostfwd |
| VPN-профиль для гостя | **B/C** | — | ✅ | VpnService хоста маршрутизирует трафик гостя — **Later** |
| Шифрование образов | **A** | ✅ (Later — MVP: app-storage) | ✅ full-disk | AES-256 в файловом слое; full-disk — **Later** |
| Запрет доступа гостя к хостовым разделам | **A** | ✅ | — | по умолчанию изоляция, каждый доступ — явное разрешение |
| Аудит опасных действий | **A** | ✅ | — | таблица AuditEvent, локально, без выгрузки |
| Сценарии «создать → импортировать → загрузить → снимок» | **A** | ✅ (простые) | планировщик | конечный автомат + WorkManager; cron-планировщик — **Later** |
| CLI/ADB-команды для автоматизации | **A/B** | ✅ (adb shell am start с extras) | ✅ отдельный CLI | — |
| Экспорт/импорт конфигурации | **A** | ✅ | — | JSON-схема + контрольная сумма |
| Отчёт «почему функция недоступна» | **A** | ✅ | — | DeviceCapabilityDetector (KVM/AVF/root/ADB/RAM/ABI) |
| AVF (Android Virtualization Framework) | **B** | ✅ (детект) | ✅ полный | требует устройство с AVF (Pixel +特定 builds / Android 15+); иначе **C** |
| QEMU TCG | **A** | ✅ | — | медленно, но работает на любом ARM64/x86_64 хосте |
| Обход FRP / DRM / чужих защит | **—** | ❌ никогда | ❌ | вне области продукта |

¹ На нерутированном Android `tmpfs` обычным приложением не монтируется — в MVP
RAM-режим реализуется как «диск в app storage, который гарантированно стирается
при stop» + native-слой пытается использовать tmpfs при наличии прав; интерфейс и
гарантия «данные исчезают» не меняются.

² Userspace-чтение ext4 без root — через нативный парсер (ext2fs-библиотека) или
`e2fsprogs` в app sandbox; запись в образ — через перезапись блоков образа, не через
реальный mount.

---

## 3. Архитектура и структура проекта

```
UI (Jetpack Compose, Material 3)
   │  ViewModel + StateFlow
   ▼
Domain (use cases, модели, политики подтверждений)
   │
   ▼
Data (Room/SQLite — метаданные; файлы — образы, снимки, журналы)
   │
   ▼
Native Runtime (JNI → C: QEMU TCG / AVF-мост, VirtIO block/net, tmpfs-overlay,
                userspace ext4-парсер, метрики)
   │
   ▼
Host Bridge (ADB over TCP / Shizuku / root — детект возможностей и делегирование
             команд хоста; при отсутствии — GuideOnly-режим)
```

**Слои и правила:**

- UI не знает про JNI; Domain не знает про Room; Data не знает про Compose.
- Все «опасные» действия проходят через `ConfirmActionUseCase` → пишут `AuditEvent`.
- `DeviceCapabilityDetector` — единственный источник правды, что реально доступно;
  каждый экран читает его и показывает отчёт «почему недоступно».
- Работа гостя — в `InstanceForegroundService` (foreground, sticky), чтобы система
  не убивала VM при уходе в фон.

**Структура репозитория:**

```
├── README.md                 ← этот документ (видение, таблица, план, риски)
├── docs/
│   ├── CAPABILITIES.md       ← матрица A/B/C по каждой функции
│   ├── DATA_MODEL.md         ← схема данных (Room + файловая)
│   └── MVP_PLAN.md           ← план 2–4 недели + критерии приёмки
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/libs.versions.toml
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/droidramlab/
        │   ├── DroidRamLabApp.kt, MainActivity.kt
        │   ├── ui/            ← theme, navigation, screens, components
        │   ├── domain/        ← model, repo-интерфейсы, use cases
        │   ├── data/          ← Room (entities/dao/db), repo-имплементации, files
        │   ├── runtime/       ← NativeBridge (JNI), VirtualRuntime, Qemu/Avf, RAM-overlay
        │   ├── host/          ← HostBridge: ADB/Shizuku/root
        │   ├── capability/    ← DeviceCapabilityDetector
        │   └── service/       ← InstanceForegroundService
        └── cpp/               ← CMake, native_runtime.cpp (JNI-заглушки + реальные детекты)
```

---

## 4. Схема данных

Подробно — [docs/DATA_MODEL.md](docs/DATA_MODEL.md). Сводка:

```
Instance(id, name, apiLevel, abi, ramMb, cpuCores, dpi, resolution,
         diskSizeMb, imageType, storageMode[RAM|PERSISTENT|HYBRID],
         state[CREATED|BOOTING|RUNNING|PAUSED|STOPPED|ERROR],
         bootProfileId, networkMode[NAT|OFF], isolationFlag, createdAt)

Image(id, kind[ROM_ZIP|RAW_IMG|QCOW2|SPARSE|CLONED_SYSTEM], path,
      sha256, sizeBytes, source, validationStatus, importedAt)

Snapshot(id, instanceId, kind[RAM|DISK|BOTH], path, sizeBytes,
         parentSnapshotId, createdAt, note)

BootProfile(id, instanceId, mode[NORMAL|RECOVERY|FASTBOOT|DOWNLOAD],
            kernelArgs, firmwarePath, lastBootedAt)

FileOperation(id, instanceId, opType, path, targetPath,
              status[PENDING|DONE|FAILED], confirmed, snapshotIdBefore)

AuditEvent(id, ts, actor[USER|SYSTEM], action, target, riskLevel[LOW|HIGH],
           detailJson, acknowledged)

DeviceCapability(key, level[READY|REQUIRES_ROOT|REQUIRES_ADB|GUIDE_ONLY|UNAVAILABLE],
                 reason, checkedAt)
   -- ключи: kvm, avf, qemu_tcg, root, adb_tcp, shizuku, free_ram, abi, thermal...
```

Файловая схема: `files/instances/<id>/disk.qcow2`, `files/instances/<id>/ram/`
(tmpfs или staging), `files/snapshots/<id>/`, `files/import/<sha256>/`,
`files/audit/audit-YYYYMM.ndjson`.

---

## 5. Пошаговый план MVP (2–4 недели)

Подробный недельный план — [docs/MVP_PLAN.md](docs/MVP_PLAN.md).

| Неделя | Цель | Результат |
|---|---|---|
| **1** | Каркас + данные + возможности | Проект собирается; Room-модель; Dashboard со списком; `DeviceCapabilityDetector` + экран «Что реально поддерживает ваше устройство»; нативный JNI-модуль с детектом KVM/прав |
| **2** | Создание, импорт, запуск | Мастер создания экземпляра; импорт ROM/ZIP и образа с валидацией/SHA-256/прогрессом/отменой; запуск Normal boot в QEMU TCG с честным предупреждением о скорости; RAM-only режим |
| **3** | Инструменты лаборатории | Снимок/откат/клон; двухпанельный файловый менеджер с подтверждениями и корзиной; ADB-консоль (shell/logcat/install/push-pull); порт-форвардинг |
| **4** | Хвосты и приёмка | Recovery/Fastboot/Download: команды для гостя + гид для хоста; мониторинг и лимиты; аудит; отчёт совместимости; прогон критериев приёмки |

**Критерии приёмки ( Definition of Done ):**

1. Пользователь создаёт экземпляр и видит его в списке.
2. Пользователь импортирует ROM и получает валидацию **или** понятную ошибку.
3. Экземпляр запускается в RAM-режиме; после остановки данные не сохраняются,
   если не сделан снимок.
4. Файловый менеджер выполняет копирование/удаление/переименование с подтверждением.
5. Снимок и откат работают.
6. ADB-консоль подключается к гостю.
7. Для каждой опасной функции UI объясняет: **доступно / требует root / только гид**.
8. Нет обещаний обхода защит и работы с чужими устройствами.

---

## 6. Ключевые экраны и навигация

```
Dashboard (список экземпляров + кнопка «+»)
 ├── CreateInstanceWizard (шаги: Имя → Профиль ОС → Ресурсы → Хранилище → Подтверждение)
 ├── InstanceDetail
 │    ├── BootScreen (выбор режима: Normal/Recovery/Fastboot/Download + предупреждения)
 │    ├── FileManager (двухпанельный: хост ↔ гость / внутри образа)
 │    ├── Console (ADB: shell, logcat, install, push/pull, порты)
 │    └── Snapshots (список, откат, клон, экспорт/импорт)
 ├── ImportImage (ZIP/ROM/готовый образ; прогресс, отмена, журнал)
 ├── Capabilities («Что реально поддерживает ваше устройство» + отчёты)
 └── Settings (безопасность, аудит, сеть, экспорт/импорт конфигурации)
```

- **Dashboard** — карточки: статус-чип, версия API, режим хранения, RAM/CPU,
  кнопки Start/Stop/Pause/Snapshot/Restore/Delete.
- **BootScreen** — каждый режим с пометкой уровня: `[A]` / `[B]` / `[C — гид]`;
  для хостовых перезагрузок — обязательное предупреждение о потере данных и
  ввод причины подтверждения.
- **FileManager** — две панели (лево: хост/импорт, право: содержимое образа),
 .toolbar операций, индикатор «системный файл — нужен дополнительный confirm».
- **Console** — строка состояния подключения ADB, поле ввода, табы shell/logcat.

---

## 7. Риски и честные ограничения

| Риск / ограничение | Реальность | Что делаем |
|---|---|---|
| **AVF/KVM есть не на всех устройствах** | AVF доступен на ограниченном наборе (Pixel и др. с нужной прошивкой); `/dev/kvm` на большинстве телефонов отсутствует | Детект → если нет: QEMU TCG + явное предупреждение «эмуляция в 10–50× медленнее» |
| **TCG-скорость** | Android гость под TCG на телефоне — очень медленно (минуты на загрузку) | Честный баннер скорости, профиль «лёгкий гость» (min Android, 1 ядро) |
| **tmpfs без root** | Обычное приложение не монтирует tmpfs | RAM-режим = staging-диск с гарантированным стиранием; native пытается tmpfs при правах |
| **ext4-запись без root** | Нет `mount` без root | Userspace-парсер образа + запись на уровне блоков образа; операции — через snapshot-откат |
| **Клонирование текущей ОС** | HAL/драйверы/AVB несовместимы; гость может не загрузиться никогда | **[B]** только с root; двойное предупреждение, профиль «generic AOSP», без гарантий |
| **Download mode** | Реальный download mode — прошивка железа хоста | Для гостя: гид/симуляция **[C]**; для хоста: гид + команды только где ADB/Shizuku |
| **Перезагрузка хоста в recovery/fastboot** | Потеря данных, анлок-риск | Только через подтверждение с вводом причины; без прав — **[C]** инструкция |
| **Ограничения foreground service (Android 12+)** | Фоновые ограничения, battery optimizers | Sticky foreground service + напоминание о white-list; честный статус в UI |
| **Производители убивают фоновые процессы** | MIUI/ColorOS и др. | Экран «Оптимизация батареи» с гидом; статус VM может стать ERROR — показываем причину |
| **Правовая область** | Лицензии ROM, DMCA-подобные вопросы | Импорт только файлов пользователя; нет скачивания образов из сети в MVP; аудит |
| **Безопасность гостя** | Гость с сетью хоста может быть атакующей стороной | Изоляция по умолчанию, NAT без пробросов, каждый проброс — явное действие в аудите |

---

## 8. Каркас кода

Скелет приложения уже в репозитории: Kotlin + Jetpack Compose (Material 3) + Room +
JNI-модуль на C (CMake), заглушки `QemuRuntime`/`AvfRuntime`, RAM-overlay,
`HostBridge` (ADB/Shizuku/root) и двухпанельный файловый менеджер с подтверждениями.
См. `app/src/main/java/com/droidramlab/` и `app/src/main/cpp/`.

**Быстрый старт (нужен Android Studio / SDK 35 + NDK + CMake 3.22):**

Откройте корень репозитория в Android Studio и запустите `:app:assembleDebug`.
Gradle закреплён wrapper'ом (8.9) — в настройках IDE выберите
**Use Gradle wrapper** (File → Settings → Build → Gradle), не «bundled/локальный Gradle 9»:

```bash
./gradlew :app:assembleDebug   # Linux/macOS
gradlew.bat :app:assembleDebug # Windows
```

> Нативная заглушка возвращает `NOT_IMPLEMENTED` для запуска VM до недели 2 плана —
> это осознанно: UI показывает реальную причину, а не имитацию запуска.
