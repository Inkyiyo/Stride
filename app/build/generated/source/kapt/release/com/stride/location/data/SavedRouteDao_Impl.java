package com.stride.location.data;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class SavedRouteDao_Impl implements SavedRouteDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<SavedRouteEntity> __insertionAdapterOfSavedRouteEntity;

  private final EntityDeletionOrUpdateAdapter<SavedRouteEntity> __deletionAdapterOfSavedRouteEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteById;

  public SavedRouteDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfSavedRouteEntity = new EntityInsertionAdapter<SavedRouteEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `saved_routes` (`id`,`name`,`pointsJson`,`totalDistanceMeters`,`pointCount`,`minSpeedMps`,`maxSpeedMps`,`driftEnabled`,`maxDriftMeters`,`cadenceEnabled`,`minCadenceSpm`,`maxCadenceSpm`,`loopMode`,`createdAt`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SavedRouteEntity entity) {
        statement.bindLong(1, entity.getId());
        if (entity.getName() == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.getName());
        }
        if (entity.getPointsJson() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getPointsJson());
        }
        statement.bindDouble(4, entity.getTotalDistanceMeters());
        statement.bindLong(5, entity.getPointCount());
        statement.bindDouble(6, entity.getMinSpeedMps());
        statement.bindDouble(7, entity.getMaxSpeedMps());
        final int _tmp = entity.getDriftEnabled() ? 1 : 0;
        statement.bindLong(8, _tmp);
        statement.bindDouble(9, entity.getMaxDriftMeters());
        final int _tmp_1 = entity.getCadenceEnabled() ? 1 : 0;
        statement.bindLong(10, _tmp_1);
        statement.bindLong(11, entity.getMinCadenceSpm());
        statement.bindLong(12, entity.getMaxCadenceSpm());
        if (entity.getLoopMode() == null) {
          statement.bindNull(13);
        } else {
          statement.bindString(13, entity.getLoopMode());
        }
        statement.bindLong(14, entity.getCreatedAt());
      }
    };
    this.__deletionAdapterOfSavedRouteEntity = new EntityDeletionOrUpdateAdapter<SavedRouteEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `saved_routes` WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SavedRouteEntity entity) {
        statement.bindLong(1, entity.getId());
      }
    };
    this.__preparedStmtOfDeleteById = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM saved_routes WHERE id = ?";
        return _query;
      }
    };
  }

  @Override
  public Object insert(final SavedRouteEntity route, final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfSavedRouteEntity.insertAndReturnId(route);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object delete(final SavedRouteEntity route, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __deletionAdapterOfSavedRouteEntity.handle(route);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteById(final long id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteById.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteById.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<SavedRouteEntity>> observeAll() {
    final String _sql = "SELECT * FROM saved_routes ORDER BY createdAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"saved_routes"}, new Callable<List<SavedRouteEntity>>() {
      @Override
      @NonNull
      public List<SavedRouteEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfPointsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "pointsJson");
          final int _cursorIndexOfTotalDistanceMeters = CursorUtil.getColumnIndexOrThrow(_cursor, "totalDistanceMeters");
          final int _cursorIndexOfPointCount = CursorUtil.getColumnIndexOrThrow(_cursor, "pointCount");
          final int _cursorIndexOfMinSpeedMps = CursorUtil.getColumnIndexOrThrow(_cursor, "minSpeedMps");
          final int _cursorIndexOfMaxSpeedMps = CursorUtil.getColumnIndexOrThrow(_cursor, "maxSpeedMps");
          final int _cursorIndexOfDriftEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "driftEnabled");
          final int _cursorIndexOfMaxDriftMeters = CursorUtil.getColumnIndexOrThrow(_cursor, "maxDriftMeters");
          final int _cursorIndexOfCadenceEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "cadenceEnabled");
          final int _cursorIndexOfMinCadenceSpm = CursorUtil.getColumnIndexOrThrow(_cursor, "minCadenceSpm");
          final int _cursorIndexOfMaxCadenceSpm = CursorUtil.getColumnIndexOrThrow(_cursor, "maxCadenceSpm");
          final int _cursorIndexOfLoopMode = CursorUtil.getColumnIndexOrThrow(_cursor, "loopMode");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final List<SavedRouteEntity> _result = new ArrayList<SavedRouteEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SavedRouteEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpName;
            if (_cursor.isNull(_cursorIndexOfName)) {
              _tmpName = null;
            } else {
              _tmpName = _cursor.getString(_cursorIndexOfName);
            }
            final String _tmpPointsJson;
            if (_cursor.isNull(_cursorIndexOfPointsJson)) {
              _tmpPointsJson = null;
            } else {
              _tmpPointsJson = _cursor.getString(_cursorIndexOfPointsJson);
            }
            final double _tmpTotalDistanceMeters;
            _tmpTotalDistanceMeters = _cursor.getDouble(_cursorIndexOfTotalDistanceMeters);
            final int _tmpPointCount;
            _tmpPointCount = _cursor.getInt(_cursorIndexOfPointCount);
            final double _tmpMinSpeedMps;
            _tmpMinSpeedMps = _cursor.getDouble(_cursorIndexOfMinSpeedMps);
            final double _tmpMaxSpeedMps;
            _tmpMaxSpeedMps = _cursor.getDouble(_cursorIndexOfMaxSpeedMps);
            final boolean _tmpDriftEnabled;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfDriftEnabled);
            _tmpDriftEnabled = _tmp != 0;
            final double _tmpMaxDriftMeters;
            _tmpMaxDriftMeters = _cursor.getDouble(_cursorIndexOfMaxDriftMeters);
            final boolean _tmpCadenceEnabled;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfCadenceEnabled);
            _tmpCadenceEnabled = _tmp_1 != 0;
            final int _tmpMinCadenceSpm;
            _tmpMinCadenceSpm = _cursor.getInt(_cursorIndexOfMinCadenceSpm);
            final int _tmpMaxCadenceSpm;
            _tmpMaxCadenceSpm = _cursor.getInt(_cursorIndexOfMaxCadenceSpm);
            final String _tmpLoopMode;
            if (_cursor.isNull(_cursorIndexOfLoopMode)) {
              _tmpLoopMode = null;
            } else {
              _tmpLoopMode = _cursor.getString(_cursorIndexOfLoopMode);
            }
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            _item = new SavedRouteEntity(_tmpId,_tmpName,_tmpPointsJson,_tmpTotalDistanceMeters,_tmpPointCount,_tmpMinSpeedMps,_tmpMaxSpeedMps,_tmpDriftEnabled,_tmpMaxDriftMeters,_tmpCadenceEnabled,_tmpMinCadenceSpm,_tmpMaxCadenceSpm,_tmpLoopMode,_tmpCreatedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getById(final long id, final Continuation<? super SavedRouteEntity> $completion) {
    final String _sql = "SELECT * FROM saved_routes WHERE id = ? LIMIT 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<SavedRouteEntity>() {
      @Override
      @Nullable
      public SavedRouteEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfPointsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "pointsJson");
          final int _cursorIndexOfTotalDistanceMeters = CursorUtil.getColumnIndexOrThrow(_cursor, "totalDistanceMeters");
          final int _cursorIndexOfPointCount = CursorUtil.getColumnIndexOrThrow(_cursor, "pointCount");
          final int _cursorIndexOfMinSpeedMps = CursorUtil.getColumnIndexOrThrow(_cursor, "minSpeedMps");
          final int _cursorIndexOfMaxSpeedMps = CursorUtil.getColumnIndexOrThrow(_cursor, "maxSpeedMps");
          final int _cursorIndexOfDriftEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "driftEnabled");
          final int _cursorIndexOfMaxDriftMeters = CursorUtil.getColumnIndexOrThrow(_cursor, "maxDriftMeters");
          final int _cursorIndexOfCadenceEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "cadenceEnabled");
          final int _cursorIndexOfMinCadenceSpm = CursorUtil.getColumnIndexOrThrow(_cursor, "minCadenceSpm");
          final int _cursorIndexOfMaxCadenceSpm = CursorUtil.getColumnIndexOrThrow(_cursor, "maxCadenceSpm");
          final int _cursorIndexOfLoopMode = CursorUtil.getColumnIndexOrThrow(_cursor, "loopMode");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final SavedRouteEntity _result;
          if (_cursor.moveToFirst()) {
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpName;
            if (_cursor.isNull(_cursorIndexOfName)) {
              _tmpName = null;
            } else {
              _tmpName = _cursor.getString(_cursorIndexOfName);
            }
            final String _tmpPointsJson;
            if (_cursor.isNull(_cursorIndexOfPointsJson)) {
              _tmpPointsJson = null;
            } else {
              _tmpPointsJson = _cursor.getString(_cursorIndexOfPointsJson);
            }
            final double _tmpTotalDistanceMeters;
            _tmpTotalDistanceMeters = _cursor.getDouble(_cursorIndexOfTotalDistanceMeters);
            final int _tmpPointCount;
            _tmpPointCount = _cursor.getInt(_cursorIndexOfPointCount);
            final double _tmpMinSpeedMps;
            _tmpMinSpeedMps = _cursor.getDouble(_cursorIndexOfMinSpeedMps);
            final double _tmpMaxSpeedMps;
            _tmpMaxSpeedMps = _cursor.getDouble(_cursorIndexOfMaxSpeedMps);
            final boolean _tmpDriftEnabled;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfDriftEnabled);
            _tmpDriftEnabled = _tmp != 0;
            final double _tmpMaxDriftMeters;
            _tmpMaxDriftMeters = _cursor.getDouble(_cursorIndexOfMaxDriftMeters);
            final boolean _tmpCadenceEnabled;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfCadenceEnabled);
            _tmpCadenceEnabled = _tmp_1 != 0;
            final int _tmpMinCadenceSpm;
            _tmpMinCadenceSpm = _cursor.getInt(_cursorIndexOfMinCadenceSpm);
            final int _tmpMaxCadenceSpm;
            _tmpMaxCadenceSpm = _cursor.getInt(_cursorIndexOfMaxCadenceSpm);
            final String _tmpLoopMode;
            if (_cursor.isNull(_cursorIndexOfLoopMode)) {
              _tmpLoopMode = null;
            } else {
              _tmpLoopMode = _cursor.getString(_cursorIndexOfLoopMode);
            }
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            _result = new SavedRouteEntity(_tmpId,_tmpName,_tmpPointsJson,_tmpTotalDistanceMeters,_tmpPointCount,_tmpMinSpeedMps,_tmpMaxSpeedMps,_tmpDriftEnabled,_tmpMaxDriftMeters,_tmpCadenceEnabled,_tmpMinCadenceSpm,_tmpMaxCadenceSpm,_tmpLoopMode,_tmpCreatedAt);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
