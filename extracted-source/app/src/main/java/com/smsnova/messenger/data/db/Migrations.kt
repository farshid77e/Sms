package com.smsnova.messenger.data.db


import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN systemId INTEGER")
        db.execSQL("ALTER TABLE messages ADD COLUMN systemKind INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_messages_systemKind_systemId ON messages(systemKind, systemId)")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS list_changes (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "threadId INTEGER NOT NULL, " +
                "action TEXT NOT NULL, " +
                "reason TEXT, " +
                "at INTEGER NOT NULL)"
        )
        // FTS4 virtual tables
        db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS messages_fts USING fts4(content=\"messages\", body)")
        db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS conversations_fts USING fts4(content=\"conversations\", address, recipientName, snippet)")
        // triggers for messages
        db.execSQL("CREATE TRIGGER IF NOT EXISTS messages_ai AFTER INSERT ON messages BEGIN INSERT INTO messages_fts(rowid, body) VALUES (new.rowid, new.body); END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS messages_ad AFTER DELETE ON messages BEGIN INSERT INTO messages_fts(messages_fts, rowid, body) VALUES ('delete', old.rowid, old.body); END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS messages_au AFTER UPDATE ON messages BEGIN INSERT INTO messages_fts(messages_fts, rowid, body) VALUES ('delete', old.rowid, old.body); INSERT INTO messages_fts(rowid, body) VALUES (new.rowid, new.body); END")
        // triggers for conversations
        db.execSQL("CREATE TRIGGER IF NOT EXISTS conversations_ai AFTER INSERT ON conversations BEGIN INSERT INTO conversations_fts(rowid, address, recipientName, snippet) VALUES (new.rowid, new.address, new.recipientName, new.snippet); END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS conversations_ad AFTER DELETE ON conversations BEGIN INSERT INTO conversations_fts(conversations_fts, rowid, address, recipientName, snippet) VALUES ('delete', old.rowid, old.address, old.recipientName, old.snippet); END")
        db.execSQL("CREATE TRIGGER IF NOT EXISTS conversations_au AFTER UPDATE ON conversations BEGIN INSERT INTO conversations_fts(conversations_fts, rowid, address, recipientName, snippet) VALUES ('delete', old.rowid, old.address, old.recipientName, old.snippet); INSERT INTO conversations_fts(rowid, address, recipientName, snippet) VALUES (new.rowid, new.address, new.recipientName, new.snippet); END")
        // backfill
        db.execSQL("INSERT INTO messages_fts(rowid, body) SELECT rowid, body FROM messages")
        db.execSQL("INSERT INTO conversations_fts(rowid, address, recipientName, snippet) SELECT rowid, address, recipientName, snippet FROM conversations")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS conversation_state (" +
                "threadId INTEGER NOT NULL PRIMARY KEY, " +
                "sentBubbleColor INTEGER, " +
                "receivedBubbleColor INTEGER, " +
                "wallpaperType INTEGER NOT NULL DEFAULT 0, " +
                "wallpaperColor INTEGER NOT NULL DEFAULT 0, " +
                "wallpaperGradient TEXT NOT NULL DEFAULT '', " +
                "wallpaperImageUri TEXT NOT NULL DEFAULT '', " +
                "wallpaperBlur INTEGER NOT NULL DEFAULT 0, " +
                "wallpaperDim INTEGER NOT NULL DEFAULT 0, " +
                "soundUri TEXT NOT NULL DEFAULT '')"
        )
    }
}
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS bank_tx (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "messageId INTEGER NOT NULL, " +
                "threadId INTEGER NOT NULL, " +
                "direction TEXT NOT NULL, " +
                "amount INTEGER, " +
                "currency TEXT NOT NULL DEFAULT 'ریال', " +
                "balance INTEGER, " +
                "card TEXT, " +
                "account TEXT, " +
                "merchant TEXT, " +
                "dateTime TEXT, " +
                "bankName TEXT, " +
                "rawBody TEXT NOT NULL DEFAULT '', " +
                "createdAt INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bank_tx_messageId ON bank_tx(messageId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_tx_threadId ON bank_tx(threadId)")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversations ADD COLUMN fontScale REAL NOT NULL DEFAULT 1.0")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN isMuted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN muteUntil INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN isSpam INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN isLocked INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN trashedAt INTEGER")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN simSlotId INTEGER NOT NULL DEFAULT -1")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN simSubscriptionId INTEGER NOT NULL DEFAULT -1")
        db.execSQL("ALTER TABLE conversation_state ADD COLUMN simCarrier TEXT")
    }
}


val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversations ADD COLUMN spamSource TEXT")
    }
}


val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS spam_classification_events (" +
                "eventKey TEXT NOT NULL PRIMARY KEY, " +
                "threadId INTEGER NOT NULL, " +
                "messageSystemId INTEGER, " +
                "source TEXT NOT NULL, " +
                "isSpam INTEGER NOT NULL, " +
                "score REAL, " +
                "timestamp INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_spam_classification_events_threadId ON spam_classification_events(threadId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_spam_classification_events_timestamp ON spam_classification_events(timestamp)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_spam_classification_events_isSpam_source ON spam_classification_events(isSpam, source)")
    }
}
