
package com.eben.atmmanagement;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "ATMDatabase.db";
    private static final int DATABASE_VERSION = 2;

    private static final int MAX_ATTEMPTS = 3;

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(
            "CREATE TABLE accounts (" +
            "account_number TEXT PRIMARY KEY, " +
            "customer_name TEXT NOT NULL, " +
            "pin_hash TEXT NOT NULL, " +
            "pin_salt TEXT NOT NULL, " +
            "balance REAL NOT NULL DEFAULT 0 CHECK(balance >= 0), " +
            "failed_attempts INTEGER NOT NULL DEFAULT 0, " +
            "is_blocked INTEGER NOT NULL DEFAULT 0)"
        );

        createTransactionsTable(db);
    }

    private void createTransactionsTable(SQLiteDatabase db) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS transactions (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "reference TEXT UNIQUE NOT NULL, " +
            "account_number TEXT NOT NULL, " +
            "related_account TEXT, " +
            "type TEXT NOT NULL, " +
            "amount REAL NOT NULL CHECK(amount > 0), " +
            "balance_after REAL NOT NULL, " +
            "description TEXT, " +
            "timestamp INTEGER NOT NULL, " +
            "FOREIGN KEY(account_number) REFERENCES accounts(account_number))"
        );

        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_transactions_account " +
            "ON transactions(account_number, timestamp DESC)"
        );
    }

    @Override
    public void onUpgrade(SQLiteDatabase db,
                          int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            createTransactionsTable(db);
        }
    }

    private String generateSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);

        StringBuilder result = new StringBuilder();

        for (byte b : salt) {
            result.append(String.format(Locale.US, "%02x", b & 0xff));
        }

        return result.toString();
    }

    private String hashPin(String pin, String salt) {
        try {
            MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                (pin + salt).getBytes("UTF-8")
            );

            StringBuilder result = new StringBuilder();

            for (byte b : hash) {
                result.append(String.format(Locale.US, "%02x", b & 0xff));
            }

            return result.toString();

        } catch (Exception e) {
            throw new RuntimeException("PIN hashing failed", e);
        }
    }

    public boolean registerAccount(
            String accountNumber,
            String customerName,
            String pin,
            double openingBalance) {

        if (accountNumber == null || accountNumber.trim().isEmpty()
                || customerName == null || customerName.trim().isEmpty()
                || pin == null || !pin.matches("\\d{4}")
                || !validAmount(openingBalance, true)) {
            return false;
        }

        SQLiteDatabase db = getWritableDatabase();

        String salt = generateSalt();

        ContentValues values = new ContentValues();
        values.put("account_number", accountNumber.trim());
        values.put("customer_name", customerName.trim());
        values.put("pin_hash", hashPin(pin, salt));
        values.put("pin_salt", salt);
        values.put("balance", openingBalance);

        return db.insert("accounts", null, values) != -1;
    }

    public boolean accountExists(String accountNumber) {
        try (Cursor cursor = getReadableDatabase().rawQuery(
            "SELECT 1 FROM accounts WHERE account_number = ?",
            new String[]{accountNumber})) {
            return cursor.moveToFirst();
        }
    }

    public boolean verifyPin(String accountNumber, String pin) {
        if (accountNumber == null || pin == null) return false;

        try (Cursor cursor = getReadableDatabase().rawQuery(
            "SELECT pin_hash, pin_salt, is_blocked " +
            "FROM accounts WHERE account_number = ?",
            new String[]{accountNumber})) {

            if (!cursor.moveToFirst() || cursor.getInt(2) == 1) {
                return false;
            }

            String stored = cursor.getString(0);
            String calculated = hashPin(pin, cursor.getString(1));

            return MessageDigest.isEqual(
                stored.getBytes(),
                calculated.getBytes()
            );
        }
    }

    public Cursor getAccount(String accountNumber) {
        return getReadableDatabase().rawQuery(
            "SELECT account_number, customer_name, balance, " +
            "failed_attempts, is_blocked " +
            "FROM accounts WHERE account_number = ?",
            new String[]{accountNumber}
        );
    }

    public void recordFailedAttempt(String account, int attempts) {
        ContentValues values = new ContentValues();
        values.put("failed_attempts", attempts);
        values.put("is_blocked", attempts >= MAX_ATTEMPTS ? 1 : 0);

        getWritableDatabase().update(
            "accounts", values,
            "account_number = ?", new String[]{account}
        );
    }

    public void blockAccount(String account) {
        ContentValues values = new ContentValues();
        values.put("is_blocked", 1);

        getWritableDatabase().update(
            "accounts", values,
            "account_number = ?", new String[]{account}
        );
    }

    public void resetAttempts(String account) {
        ContentValues values = new ContentValues();
        values.put("failed_attempts", 0);

        getWritableDatabase().update(
            "accounts", values,
            "account_number = ?", new String[]{account}
        );
    }

    private boolean validAmount(double amount, boolean allowZero) {
        return Double.isFinite(amount)
            && (allowZero ? amount >= 0 : amount > 0)
            && amount <= 1_000_000_000_000.0;
    }

    private String newReference() {
        return "ATM-" + UUID.randomUUID()
            .toString().replace("-", "")
            .substring(0, 16).toUpperCase(Locale.US);
    }

    private void recordTransaction(
            SQLiteDatabase db,
            String account,
            String relatedAccount,
            String type,
            double amount,
            double balance,
            String description) {

        ContentValues values = new ContentValues();

        values.put("reference", newReference());
        values.put("account_number", account);
        values.put("related_account", relatedAccount);
        values.put("type", type);
        values.put("amount", amount);
        values.put("balance_after", balance);
        values.put("description", description);
        values.put("timestamp", System.currentTimeMillis());

        long result = db.insertOrThrow("transactions", null, values);

        if (result == -1) {
            throw new IllegalStateException("Transaction record failed");
        }
    }

    private double readBalance(SQLiteDatabase db, String account) {
        try (Cursor c = db.rawQuery(
            "SELECT balance FROM accounts WHERE account_number = ?",
            new String[]{account})) {

            if (!c.moveToFirst()) {
                throw new IllegalStateException("Account not found");
            }

            return c.getDouble(0);
        }
    }

  public boolean deposit(String account, double amount) {
    if (account == null || !validAmount(amount, false)) {
        return false;
    }

    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();

    try {
        android.database.sqlite.SQLiteStatement statement =
            db.compileStatement(
                "UPDATE accounts SET balance = balance + ? " +
                "WHERE account_number = ? AND is_blocked = 0"
            );

        statement.bindDouble(1, amount);
        statement.bindString(2, account);

        int updated = statement.executeUpdateDelete();
        statement.close();

        if (updated != 1) return false;

        double balance = readBalance(db, account);

        recordTransaction(
            db, account, null,
            "DEPOSIT", amount, balance,
            "Cash deposit"
        );

        db.setTransactionSuccessful();
        return true;

    } catch (Exception e) {
        return false;
    } finally {
        db.endTransaction();
    }
}

    public boolean withdraw(String account, double amount) {
    if (account == null || !validAmount(amount, false)) {
        return false;
    }

    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();

    try {
        android.database.sqlite.SQLiteStatement statement =
            db.compileStatement(
                "UPDATE accounts SET balance = balance - ? " +
                "WHERE account_number = ? " +
                "AND is_blocked = 0 AND balance >= ?"
            );

        statement.bindDouble(1, amount);
        statement.bindString(2, account);
        statement.bindDouble(3, amount);

        int updated = statement.executeUpdateDelete();
        statement.close();

        if (updated != 1) return false;

        double balance = readBalance(db, account);

        recordTransaction(
            db, account, null,
            "WITHDRAWAL", amount, balance,
            "Cash withdrawal"
        );

        db.setTransactionSuccessful();
        return true;

    } catch (Exception e) {
        return false;
    } finally {
        db.endTransaction();
    }
}

   public boolean transfer(
        String sender,
        String receiver,
        double amount) {

    if (sender == null || receiver == null
            || sender.equals(receiver)
            || !validAmount(amount, false)) {
        return false;
    }

    SQLiteDatabase db = getWritableDatabase();
    db.beginTransaction();

    try {
        android.database.sqlite.SQLiteStatement debit =
            db.compileStatement(
                "UPDATE accounts SET balance = balance - ? " +
                "WHERE account_number = ? " +
                "AND is_blocked = 0 AND balance >= ?"
            );

        debit.bindDouble(1, amount);
        debit.bindString(2, sender);
        debit.bindDouble(3, amount);

        int sent = debit.executeUpdateDelete();
        debit.close();

        if (sent != 1) return false;

        android.database.sqlite.SQLiteStatement credit =
            db.compileStatement(
                "UPDATE accounts SET balance = balance + ? " +
                "WHERE account_number = ? AND is_blocked = 0"
            );

        credit.bindDouble(1, amount);
        credit.bindString(2, receiver);

        int received = credit.executeUpdateDelete();
        credit.close();

        if (received != 1) return false;

        double senderBalance = readBalance(db, sender);
        double receiverBalance = readBalance(db, receiver);

        recordTransaction(
            db, sender, receiver,
            "TRANSFER_OUT", amount, senderBalance,
            "Transfer to " + receiver
        );

        recordTransaction(
            db, receiver, sender,
            "TRANSFER_IN", amount, receiverBalance,
            "Transfer from " + sender
        );

        db.setTransactionSuccessful();
        return true;

    } catch (Exception e) {
        return false;
    } finally {
        db.endTransaction();
    }
}

    public Cursor getTransactions(String account) {
        return getReadableDatabase().rawQuery(
            "SELECT reference, type, amount, balance_after, " +
            "related_account, description, timestamp " +
            "FROM transactions WHERE account_number = ? " +
            "ORDER BY timestamp DESC",
            new String[]{account}
        );
    }
}
