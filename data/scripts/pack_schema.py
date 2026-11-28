"""Create the required SQLite tables and maintain the external-content FTS5 index."""
import sqlite3

SCHEMA = '''
CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL);
CREATE TABLE place (
  id INTEGER PRIMARY KEY, name TEXT NOT NULL, name_hi TEXT, category TEXT NOT NULL,
  lat REAL NOT NULL, lon REAL NOT NULL, district TEXT NOT NULL, altitude_m INTEGER,
  summary TEXT, tips TEXT, source TEXT NOT NULL, updated_at TEXT NOT NULL
);
CREATE VIRTUAL TABLE place_fts USING fts5(name, name_hi, summary, tips, content='place', content_rowid='id');
CREATE TRIGGER place_ai AFTER INSERT ON place BEGIN
  INSERT INTO place_fts(rowid, name, name_hi, summary, tips) VALUES (new.id, new.name, new.name_hi, new.summary, new.tips);
END;
CREATE TRIGGER place_ad AFTER DELETE ON place BEGIN
  INSERT INTO place_fts(place_fts, rowid, name, name_hi, summary, tips) VALUES ('delete', old.id, old.name, old.name_hi, old.summary, old.tips);
END;
CREATE TRIGGER place_au AFTER UPDATE ON place BEGIN
  INSERT INTO place_fts(place_fts, rowid, name, name_hi, summary, tips) VALUES ('delete', old.id, old.name, old.name_hi, old.summary, old.tips);
  INSERT INTO place_fts(rowid, name, name_hi, summary, tips) VALUES (new.id, new.name, new.name_hi, new.summary, new.tips);
END;
CREATE TABLE safety_note (id INTEGER PRIMARY KEY, topic TEXT NOT NULL, text TEXT NOT NULL, reviewed_on TEXT NOT NULL);
CREATE TABLE live_cache (key TEXT PRIMARY KEY, payload TEXT NOT NULL, fetched_at TEXT NOT NULL);
CREATE TABLE checked_place (place_id INTEGER PRIMARY KEY REFERENCES place(id), checked_on TEXT NOT NULL);
'''


def create_schema(connection: sqlite3.Connection) -> None:
    connection.executescript(SCHEMA)
