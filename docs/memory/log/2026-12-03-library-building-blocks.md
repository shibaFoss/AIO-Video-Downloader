# 2026-12-03 — added library building-block classes (tickets 21..77)

Tickets `.scratch/library-utils/issues/21..77`. No comments. BUILD SUCCESSFUL. 

## Added (process/base/networks/storage/views/concurrent)
process: ResourceProvider, SystemServiceProvider, FeatureFlags, BuildInfo, DependencyContainer,
ServiceLocator. concurrent: AppDispatchers, AppScope. base: LifecycleExtensions. 
views(+base): ViewBinding, SafeViewModel, SavedState, SimpleListAdapter, DiffUtil, ItemTouchHelper,
SimpleOnItemClick, UiState(sealed), LoadingState, EmptyState, ErrorState, Paging, SearchViewHelper,
Theme, ColorUtility, DrawableUtility, IconUtility. 
networks: ConnectivityManager, NetworkMonitor, ConnectionType, RetryPolicy, Backoff, RequestQueue,
RequestInterceptor, AuthInterceptor, CertificatePinning, UserAgent. 
storage: PreferencesStore, SecurePreferences, FileBrowser, FileNode, FileOperations, FileSorter,
FileSearch, FileTrash, FileConflictResolver, StorageVolumeManager, StorageInfo, DocumentFileProvider,
FileClipboard, ArchiveHandler, MediaFileClassifier, SafStorage, FilePermissions. 

## Skipped (deps/repo rules; ticketed OPEN)
Snackbar + Fab: com.google.android.material REMOVED. SwipeRefresh: androidx.swiperefreshlayout not
cached/offline. SecurePreferences: NO androidx.security.crypto -> SharedPreferences + KeystoreUtility. 
AppDispatchers/AppScope: NOT new executor (house ThreadTask). 

## Conventions
com.tubeaio.R, LoggerUtils where logging, @NonNull/@Nullable, @ColorInt/@ColorRes, @DrawableRes,
@StringRes, no comments, no AsyncTask/rawThread/new executor. 

## Fixed during build
Used existing drawable R.drawable.ic_rd_primary (no ic_launcher_foreground). 
FileStorageUtility.isVideo/isAudio are DocumentFile -> is*ByName. 

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL. No tests; not runtime-tested.

## Note
`FeatureFlags` in process references storage.PreferencesStore. 
