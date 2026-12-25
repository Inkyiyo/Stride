package com.stride.location.data;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class StrideDatabase_Impl extends StrideDatabase {
  private volatile SavedRouteDao _savedRouteDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `saved_routes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `pointsJson` TEXT NOT NULL, `totalDistanceMeters` REAL NOT NULL, `pointCount` INTEGER NOT NULL, `minSpeedMps` REAL NOT NULL, `maxSpeedMps` REAL NOT NULL, `driftEnabled` INTEGER NOT NULL, `maxDriftMeters` REAL NOT NULL, `cadenceEnabled` INTEGER NOT NULL, `minCadenceSpm` INTEGER NOT NULL, `maxCadenceSpm` INTEGER NOT NULL, `loopMode` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '9275fc3760f3a6598cbb1121b772ceab')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `saved_routes`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsSavedRoutes = new HashMap<String, TableInfo.Column>(14);
        _columnsSavedRoutes.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("pointsJson", new TableInfo.Column("pointsJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("totalDistanceMeters", new TableInfo.Column("totalDistanceMeters", "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("pointCount", new TableInfo.Column("pointCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("minSpeedMps", new TableInfo.Column("minSpeedMps", "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("maxSpeedMps", new TableInfo.Column("maxSpeedMps", "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("driftEnabled", new TableInfo.Column("driftEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("maxDriftMeters", new TableInfo.Column("maxDriftMeters", "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("cadenceEnabled", new TableInfo.Column("cadenceEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("minCadenceSpm", new TableInfo.Column("minCadenceSpm", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("maxCadenceSpm", new TableInfo.Column("maxCadenceSpm", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("loopMode", new TableInfo.Column("loopMode", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSavedRoutes.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSavedRoutes = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSavedRoutes = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSavedRoutes = new TableInfo("saved_routes", _columnsSavedRoutes, _foreignKeysSavedRoutes, _indicesSavedRoutes);
        final TableInfo _existingSavedRoutes = TableInfo.read(db, "saved_routes");
        if (!_infoSavedRoutes.equals(_existingSavedRoutes)) {
          return new RoomOpenHelper.ValidationResult(false, "saved_routes(com.stride.location.data.SavedRouteEntity).\n"
                  + " Expected:\n" + _infoSavedRoutes + "\n"
                  + " Found:\n" + _existingSavedRoutes);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "9275fc3760f3a6598cbb1121b772ceab", "dbdc3a84aca8eff1dc06c1f75dbf42ba");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "saved_routes");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `saved_routes`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(SavedRouteDao.class, SavedRouteDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public SavedRouteDao savedRouteDao() {
    if (_savedRouteDao != null) {
      return _savedRouteDao;
    } else {
      synchronized(this) {
        if(_savedRouteDao == null) {
          _savedRouteDao = new SavedRouteDao_Impl(this);
        }
        return _savedRouteDao;
      }
    }
  }
}
