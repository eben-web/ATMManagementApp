
package com.eben.atmmanagement;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import android.database.Cursor;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {

    private DatabaseHelper db;

    private EditText accountInput;
    private EditText pinInput;

    private String currentAccount;
    private String currentCustomer;

    private final int navy = Color.rgb(20, 47, 107);
    private final int blue = Color.rgb(36, 91, 180);
    private final int bg = Color.rgb(244, 246, 250);
    private final int green = Color.rgb(22, 145, 91);
    private final int red = Color.rgb(205, 60, 70);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        db = new DatabaseHelper(this);

        showLogin();
    }

    // ===============================
    // GENERAL UI COMPONENTS
    // ===============================

    private LinearLayout screen() {

        LinearLayout layout = new LinearLayout(this);

        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.setPadding(30, 35, 30, 35);
        layout.setBackgroundColor(bg);

        return layout;
    }

    private void display(LinearLayout content) {

        ScrollView scroll = new ScrollView(this);

        scroll.setFillViewport(true);
        scroll.addView(content);

        setContentView(scroll);
    }

    private TextView text(String value, int size) {

        TextView t = new TextView(this);

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(navy);
        t.setGravity(Gravity.CENTER);

        return t;
    }

    private EditText field(String hint, boolean password) {

        EditText e = new EditText(this);

        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextSize(17);
        e.setTextColor(navy);
        e.setPadding(20, 12, 20, 12);

        e.setInputType(password
            ? InputType.TYPE_CLASS_NUMBER |
              InputType.TYPE_NUMBER_VARIATION_PASSWORD
            : InputType.TYPE_CLASS_TEXT);

        return e;
    }

    private Button button(String label) {

        Button b = new Button(this);

        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15);

        b.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(navy)
        );

        return b;
    }

    private void addButton(
            LinearLayout layout,
            Button button) {

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );

        params.setMargins(0, 8, 0, 8);

        layout.addView(button, params);
    }

    private void space(LinearLayout layout, int height) {

        View v = new View(this);

        layout.addView(
            v,
            new LinearLayout.LayoutParams(1, height)
        );
    }

    private void toast(String message) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show();
    }

    private String money(double amount) {

        return String.format(
            Locale.US,
            "KSh %,.2f",
            amount
        );
    }

    // ===============================
    // LOGIN
    // ===============================

    private void showLogin() {

        LinearLayout layout = screen();

        TextView title = text("ATM MANAGEMENT", 28);
        title.setTypeface(null, Typeface.BOLD);

        layout.addView(title);

        layout.addView(
            text("SECURE BANKING SIMULATION", 13)
        );

        space(layout, 35);

        accountInput = field("Account Number (ATM...)", false);

        // Account numbers contain the letters ATM.
        accountInput.setInputType(InputType.TYPE_CLASS_TEXT);

        pinInput = field("Enter your 4-digit PIN", true);

        layout.addView(accountInput);
        layout.addView(pinInput);

        CheckBox showPin = new CheckBox(this);

        showPin.setText("Show PIN");
        showPin.setTextColor(navy);

        layout.addView(showPin);

        showPin.setOnCheckedChangeListener((v, checked) -> {

            pinInput.setInputType(
                checked
                    ? InputType.TYPE_CLASS_NUMBER
                    : InputType.TYPE_CLASS_NUMBER |
                      InputType.TYPE_NUMBER_VARIATION_PASSWORD
            );

            pinInput.setSelection(pinInput.length());
        });

        space(layout, 20);

        Button login = button("LOGIN");
        Button register = button("CREATE NEW ACCOUNT");

        addButton(layout, login);
        addButton(layout, register);

        display(layout);

        login.setOnClickListener(v -> login());

        register.setOnClickListener(v -> showRegistration());
    }

    private void login() {

        String account =
            accountInput.getText().toString().trim();

        String pin =
            pinInput.getText().toString().trim();

        if (account.isEmpty() || pin.isEmpty()) {
            toast("Enter your account number and PIN.");
            return;
        }

        if (!db.accountExists(account)) {
            toast("Account not found.");
            return;
        }

        Cursor c = db.getAccount(account);

        boolean blocked;
        int failed;
        String customer;

        try {

            if (!c.moveToFirst()) {
                toast("Account not found.");
                return;
            }

            customer = c.getString(1);
            failed = c.getInt(3);
            blocked = c.getInt(4) == 1;

        } finally {
            c.close();
        }

        if (blocked) {
            toast("Account blocked. Contact the bank.");
            return;
        }

        if (db.verifyPin(account, pin)) {

            currentAccount = account;
            currentCustomer = customer;

            db.resetAttempts(account);

            showDashboard();

        } else {

            failed++;

            db.recordFailedAttempt(account, failed);

            if (failed >= 3) {

                db.blockAccount(account);

                toast("Three incorrect attempts. Account blocked.");

            } else {

                toast(
                    "Incorrect PIN. " +
                    (3 - failed) +
                    " attempts remaining."
                );
            }
        }
    }

    // ===============================
    // ACCOUNT REGISTRATION
    // ===============================

    private void showRegistration() {

        LinearLayout layout = screen();

        layout.addView(
            text("CREATE NEW ACCOUNT", 25)
        );

        space(layout, 20);

        EditText name = field("Customer full name", false);

        EditText pin = field("Create 4-digit PIN", true);

        EditText confirm = field("Confirm PIN", true);

        EditText balance = field("Opening balance (KSh)", false);

        balance.setInputType(
            InputType.TYPE_CLASS_NUMBER |
            InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        layout.addView(name);
        layout.addView(pin);
        layout.addView(confirm);
        layout.addView(balance);

        space(layout, 20);

        Button create = button("REGISTER ACCOUNT");

        Button back = button("BACK TO LOGIN");

        addButton(layout, create);
        addButton(layout, back);

        display(layout);

        create.setOnClickListener(v -> {

            String customer =
                name.getText().toString().trim();

            String p =
                pin.getText().toString().trim();

            String cp =
                confirm.getText().toString().trim();

            String amount =
                balance.getText().toString().trim();

            if (customer.isEmpty() ||
                p.isEmpty() ||
                cp.isEmpty() ||
                amount.isEmpty()) {

                toast("Complete all fields.");
                return;
            }

            if (!p.matches("\\d{4}")) {
                toast("PIN must contain exactly 4 digits.");
                return;
            }

            if (!p.equals(cp)) {
                toast("PINs do not match.");
                return;
            }

            double opening;

            try {

                opening = Double.parseDouble(amount);

            } catch (NumberFormatException e) {

                toast("Enter a valid opening balance.");
                return;
            }

            if (!Double.isFinite(opening) ||
                opening < 0 ||
                opening > 1_000_000_000_000.0) {

                toast("Invalid opening balance.");
                return;
            }

            String number;

            do {

                number = "ATM" +
                    (10000000 +
                    new Random().nextInt(90000000));

            } while (db.accountExists(number));

            boolean saved = db.registerAccount(
                number,
                customer,
                p,
                opening
            );

            if (saved) {

                new AlertDialog.Builder(this)

                    .setTitle("ACCOUNT CREATED")

                    .setMessage(
                        "Welcome, " + customer +
                        "\n\nYour account number:\n" +
                        number +
                        "\n\nOpening balance: " +
                        money(opening) +
                        "\n\nKeep your account number safe."
                    )

                    .setPositiveButton(
                        "CONTINUE",
                        (dialog, which) -> showLogin()
                    )

                    .setCancelable(false)

                    .show();

            } else {

                toast("Registration failed. Try again.");
            }
        });

        back.setOnClickListener(v -> showLogin());
    }

    // ===============================
    // CUSTOMER DASHBOARD
    // ===============================

    private void showDashboard() {

        LinearLayout layout = screen();

        TextView heading = text("ATM DASHBOARD", 26);

        heading.setTypeface(null, Typeface.BOLD);

        layout.addView(heading);

        space(layout, 10);

        layout.addView(
            text("WELCOME BACK", 14)
        );

        TextView customer = text(currentCustomer, 23);

        customer.setTypeface(null, Typeface.BOLD);

        layout.addView(customer);

        layout.addView(
            text("Account: " + currentAccount, 13)
        );

        space(layout, 25);

        Button balance = button("CHECK BALANCE");

        Button deposit = button("DEPOSIT MONEY");

        Button withdraw = button("WITHDRAW MONEY");

        Button transfer = button("TRANSFER MONEY");

        Button history = button("TRANSACTION HISTORY");

        Button currency = button("CURRENCY CONVERTER");

        Button logout = button("LOGOUT");

        addButton(layout, balance);
        addButton(layout, deposit);
        addButton(layout, withdraw);
        addButton(layout, transfer);
        addButton(layout, history);
        addButton(layout, currency);
        addButton(layout, logout);

        display(layout);

        balance.setOnClickListener(v -> checkBalance());

        deposit.setOnClickListener(v ->
            showAmountDialog(true)
        );

        withdraw.setOnClickListener(v ->
            showAmountDialog(false)
        );

        transfer.setOnClickListener(v ->
            showTransferDialog()
        );

        history.setOnClickListener(v ->
            showTransactionHistory()
        );

        currency.setOnClickListener(v ->
    startActivity(new android.content.Intent(
        MainActivity.this,
        CurrencyConverterActivity.class
    ))
);
        logout.setOnClickListener(v -> {

            currentAccount = null;
            currentCustomer = null;

            showLogin();
        });
    }

    // ===============================
    // BALANCE INQUIRY
    // ===============================

    private void checkBalance() {

        Cursor c = db.getAccount(currentAccount);

        try {

            if (c.moveToFirst()) {

                double amount = c.getDouble(2);

                new AlertDialog.Builder(this)

                    .setTitle("ACCOUNT BALANCE")

                    .setMessage(
                        "Customer: " + currentCustomer +
                        "\nAccount: " + currentAccount +
                        "\n\nAvailable balance:\n" +
                        money(amount)
                    )

                    .setPositiveButton("OK", null)

                    .show();

            } else {

                toast("Unable to retrieve balance.");
            }

        } finally {
            c.close();
        }
    }

    // ===============================
    // DEPOSIT AND WITHDRAWAL
    // ===============================

    private void showAmountDialog(boolean isDeposit) {

        String title = isDeposit
            ? "DEPOSIT MONEY"
            : "WITHDRAW MONEY";

        EditText amountInput = field(
            "Enter amount in KSh",
            false
        );

        amountInput.setInputType(
            InputType.TYPE_CLASS_NUMBER |
            InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        LinearLayout box = new LinearLayout(this);

        box.setPadding(35, 10, 35, 10);

        box.addView(amountInput);

        new AlertDialog.Builder(this)

            .setTitle(title)

            .setView(box)

            .setPositiveButton("CONFIRM", (dialog, which) -> {

                String value =
                    amountInput.getText().toString().trim();

                if (value.isEmpty()) {
                    toast("Enter an amount.");
                    return;
                }

                double amount;

                try {

                    amount = Double.parseDouble(value);

                } catch (NumberFormatException e) {

                    toast("Invalid amount.");
                    return;
                }

                if (!Double.isFinite(amount) ||
                    amount <= 0 ||
                    amount > 1_000_000_000_000.0) {

                    toast("Enter a valid positive amount.");
                    return;
                }

                boolean success;

                if (isDeposit) {

                    success = db.deposit(
                        currentAccount,
                        amount
                    );

                } else {

                    success = db.withdraw(
                        currentAccount,
                        amount
                    );
                }

                if (success) {

                    toast(
                        title + " successful: " +
                        money(amount)
                    );

                    checkBalance();

                } else {

                    toast(
                        isDeposit
                            ? "Deposit failed. Try again."
                            : "Withdrawal failed. Check your balance or account status."
                    );
                }
            })

            .setNegativeButton("CANCEL", null)

            .show();
    }

    // ===============================
    // MONEY TRANSFER
    // ===============================

    private void showTransferDialog() {

        LinearLayout box = new LinearLayout(this);

        box.setOrientation(LinearLayout.VERTICAL);

        box.setPadding(35, 10, 35, 10);

        EditText receiverInput = field(
            "Recipient account number",
            false
        );

        receiverInput.setInputType(
            InputType.TYPE_CLASS_TEXT
        );

        EditText amountInput = field(
            "Transfer amount (KSh)",
            false
        );

        amountInput.setInputType(
            InputType.TYPE_CLASS_NUMBER |
            InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        box.addView(receiverInput);
        box.addView(amountInput);

        new AlertDialog.Builder(this)

            .setTitle("TRANSFER MONEY")

            .setView(box)

            .setPositiveButton("TRANSFER", (dialog, which) -> {

                String receiver =
                    receiverInput.getText().toString().trim();

                String value =
                    amountInput.getText().toString().trim();

                if (receiver.isEmpty() || value.isEmpty()) {

                    toast("Complete all transfer fields.");
                    return;
                }

                if (receiver.equals(currentAccount)) {

                    toast("Cannot transfer to the same account.");
                    return;
                }

                double amount;

                try {

                    amount = Double.parseDouble(value);

                } catch (NumberFormatException e) {

                    toast("Enter a valid amount.");
                    return;
                }

                if (!Double.isFinite(amount) ||
                    amount <= 0 ||
                    amount > 1_000_000_000_000.0) {

                    toast("Invalid transfer amount.");
                    return;
                }

                boolean success = db.transfer(
                    currentAccount,
                    receiver,
                    amount
                );

                if (success) {

                    new AlertDialog.Builder(this)

                        .setTitle("TRANSFER SUCCESSFUL")

                        .setMessage(
                            "Transfer completed successfully." +
                            "\n\nRecipient: " + receiver +
                            "\nAmount: " + money(amount)
                        )

                        .setPositiveButton("OK", null)

                        .show();

                } else {

                    toast(
                        "Transfer failed. Check recipient account, balance and account status."
                    );
                }
            })

            .setNegativeButton("CANCEL", null)

            .show();
    }

    // ===============================
    // TRANSACTION HISTORY
    // ===============================

    private void showTransactionHistory() {

        Cursor c = db.getTransactions(currentAccount);

        StringBuilder records = new StringBuilder();

        try {

            if (c.moveToFirst()) {

                do {

                    String reference = c.getString(0);

                    String type = c.getString(1);

                    double amount = c.getDouble(2);

                    double balance = c.getDouble(3);

                    String related = c.getString(4);

                    String description = c.getString(5);

                    long timestamp = c.getLong(6);

                    SimpleDateFormat dateFormat =
                        new SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.getDefault()
                        );

                    String date = dateFormat.format(
                        new Date(timestamp)
                    );

                    records.append(type)
                        .append("\n")
                        .append("Amount: ")
                        .append(money(amount))
                        .append("\n");

                    if (related != null &&
                        !related.isEmpty()) {

                        records.append("Related account: ")
                            .append(related)
                            .append("\n");
                    }

                    records.append("Balance after: ")
                        .append(money(balance))
                        .append("\n");

                    records.append("Reference: ")
                        .append(reference)
                        .append("\n");

                    records.append("Date: ")
                        .append(date)
                        .append("\n");

                    if (description != null) {

                        records.append(description)
                            .append("\n");
                    }

                    records.append("--------------------------\n\n");

                } while (c.moveToNext());

            } else {

                records.append("No transactions found.");
            }

        } finally {
            c.close();
        }

        TextView historyText = text(
            records.toString(),
            14
        );

        historyText.setGravity(Gravity.START);
        historyText.setPadding(25, 20, 25, 20);

        ScrollView scroll = new ScrollView(this);

        scroll.addView(historyText);

        new AlertDialog.Builder(this)

            .setTitle("TRANSACTION HISTORY")

            .setView(scroll)

            .setPositiveButton("CLOSE", null)

            .show();
    }
}
