
package com.eben.atmmanagement;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.SpannableString;
import android.text.style.URLSpan;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;

import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CurrencyConverterActivity extends Activity {

    private final int navy = Color.rgb(20, 47, 107);
    private final int blue = Color.rgb(38, 91, 180);
    private final int background = Color.rgb(245, 247, 251);
    private final int green = Color.rgb(22, 145, 91);
    private final int dark = Color.rgb(35, 43, 57);

    private final String[] currencies = {
            "KES", "USD", "EUR", "GBP", "UGX", "TZS"
    };

    private Spinner fromSpinner, toSpinner;
    private EditText amountInput;
    private TextView resultText, rateText, statusText, updatedText;
    private Button refreshButton;

    private JSONObject rates;
    private String lastUpdated = "";
    private boolean loading = false;

    private ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private SharedPreferences preferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences(
                "currency_converter_cache", MODE_PRIVATE);

        buildScreen();
        loadCachedRates();
        fetchRates();
    }

    private void buildScreen() {

        getWindow().setStatusBarColor(navy);
        getWindow().setNavigationBarColor(navy);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(22, 24, 22, 24);
        header.setBackgroundColor(navy);

        TextView back = makeText("‹  BACK TO ATM", 15,
                Color.WHITE, true);
        back.setPadding(0, 0, 0, 18);
        back.setOnClickListener(v -> finish());

        TextView heading = makeText(
                "Currency Converter", 25, Color.WHITE, true);

        TextView subtitle = makeText(
                "Convert currencies using reference exchange rates",
                13, Color.WHITE, false);

        header.addView(back);
        header.addView(heading);
        header.addView(subtitle);

        root.addView(header);

        ScrollView scroll = new ScrollView(this);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(20, 22, 20, 25);

        TextView label = makeText(
                "AMOUNT TO CONVERT", 13, dark, true);

        content.addView(label);

        amountInput = new EditText(this);
        amountInput.setSingleLine(true);
        amountInput.setText("1000");
        amountInput.setTextSize(22);
        amountInput.setTextColor(dark);
        amountInput.setHint("Enter amount");
        amountInput.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER |
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        amountInput.setPadding(15, 14, 15, 14);
        amountInput.setBackgroundColor(Color.WHITE);

        LinearLayout.LayoutParams inputParams =
                new LinearLayout.LayoutParams(
                        -1, -2);
        inputParams.topMargin = 10;
        inputParams.bottomMargin = 22;

        content.addView(amountInput, inputParams);

        content.addView(makeText(
                "FROM CURRENCY", 13, dark, true));

        fromSpinner = new Spinner(this);
        toSpinner = new Spinner(this);

        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(
                        this,
                        android.R.layout.simple_spinner_item,
                        currencies);

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        fromSpinner.setAdapter(adapter);
        toSpinner.setAdapter(adapter);

        fromSpinner.setSelection(0);
        toSpinner.setSelection(1);

        content.addView(fromSpinner);

        TextView arrow = makeText(
                "↓", 28, blue, true);
        arrow.setGravity(Gravity.CENTER);
        arrow.setPadding(0, 8, 0, 8);

        content.addView(arrow);

        content.addView(makeText(
                "TO CURRENCY", 13, dark, true));

        content.addView(toSpinner);

        Button swapButton = new Button(this);
        swapButton.setText("SWAP CURRENCIES");
        swapButton.setTextColor(Color.WHITE);
        swapButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(blue));

        LinearLayout.LayoutParams swapParams =
                new LinearLayout.LayoutParams(-1, -2);
        swapParams.topMargin = 15;
        content.addView(swapButton, swapParams);

        LinearLayout resultCard = new LinearLayout(this);
        resultCard.setOrientation(LinearLayout.VERTICAL);
        resultCard.setPadding(20, 22, 20, 22);
        resultCard.setBackgroundColor(Color.WHITE);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(-1, -2);
        cardParams.topMargin = 24;
        cardParams.bottomMargin = 18;

        TextView resultLabel = makeText(
                "CONVERTED AMOUNT", 13, dark, true);

        resultText = makeText(
                "Waiting for exchange rates...",
                25, green, true);

        rateText = makeText(
                "Exchange rate unavailable",
                14, dark, false);

        resultCard.addView(resultLabel);
        resultCard.addView(resultText);
        resultCard.addView(rateText);

        content.addView(resultCard, cardParams);

        statusText = makeText(
                "Connecting to exchange-rate service...",
                13, dark, false);

        updatedText = makeText(
                "No exchange-rate data loaded yet",
                12, dark, false);

        content.addView(statusText);
        content.addView(updatedText);

        refreshButton = new Button(this);
        refreshButton.setText("REFRESH EXCHANGE RATES");
        refreshButton.setTextColor(Color.WHITE);
        refreshButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(navy));

        LinearLayout.LayoutParams refreshParams =
                new LinearLayout.LayoutParams(-1, -2);
        refreshParams.topMargin = 15;

        content.addView(refreshButton, refreshParams);

        TextView disclaimer = makeText(
                "Reference rates only. Actual bank, card and "
                + "mobile-money exchange rates may differ. "
                + "This converter does not move money or change "
                + "ATM account balances.",
                12, dark, false);

        disclaimer.setPadding(0, 18, 0, 12);
        content.addView(disclaimer);

        SpannableString attribution =
                new SpannableString("Rates by ExchangeRate-API");

        attribution.setSpan(
                new URLSpan("https://www.exchangerate-api.com"),
                0, attribution.length(), 0);

        TextView credit = makeText(
                "Rates by ExchangeRate-API",
                12, blue, false);

        credit.setText(attribution);
        credit.setMovementMethod(LinkMovementMethod.getInstance());

        content.addView(credit);

        scroll.addView(content);
        root.addView(scroll);

        setContentView(root);

        amountInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {
                convertAmount();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        fromSpinner.setOnItemSelectedListener(
                new SimpleSelectionListener());
        toSpinner.setOnItemSelectedListener(
                new SimpleSelectionListener());

        swapButton.setOnClickListener(v -> {
            int from = fromSpinner.getSelectedItemPosition();
            int to = toSpinner.getSelectedItemPosition();

            fromSpinner.setSelection(to);
            toSpinner.setSelection(from);

            convertAmount();
        });

        refreshButton.setOnClickListener(v -> fetchRates());
    }

    private TextView makeText(
            String value, int size, int color, boolean bold) {

        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);

        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }

        return view;
    }

    private class SimpleSelectionListener
            implements AdapterView.OnItemSelectedListener {

        @Override
        public void onItemSelected(
                AdapterView<?> parent, View view,
                int position, long id) {
            convertAmount();
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {}
    }

    private void loadCachedRates() {

        try {
            String savedRates =
                    preferences.getString("rates", null);

            lastUpdated =
                    preferences.getString("updated", "");

            if (savedRates != null) {
                rates = new JSONObject(savedRates);

                statusText.setText(
                        "OFFLINE CACHE — saved reference rates");

                updatedText.setText(
                        "Last API update: " + lastUpdated
                        + " | Cached data may be outdated");

                convertAmount();
            }

        } catch (Exception e) {
            statusText.setText("No valid cached rates available.");
        }
    }

    private void fetchRates() {

        if (loading) return;

        loading = true;
        refreshButton.setEnabled(false);
        refreshButton.setText("REFRESHING...");

        statusText.setText("Connecting to exchange-rate service...");

        executor.execute(() -> {

            HttpURLConnection connection = null;

            try {
                URL url = new URL(
                        "https://open.er-api.com/v6/latest/KES");

                connection = (HttpURLConnection)
                        url.openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(12000);

                int responseCode =
                        connection.getResponseCode();

                if (responseCode != 200) {
                    throw new Exception(
                            "Server returned HTTP " + responseCode);
                }

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                connection.getInputStream()));

                StringBuilder response = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }

                reader.close();

                JSONObject json =
                        new JSONObject(response.toString());

                if (!"success".equals(
                        json.optString("result"))) {
                    throw new Exception(
                            "Exchange-rate service returned an error.");
                }

                JSONObject receivedRates =
                        json.getJSONObject("rates");

                String updateTime =
                        json.optString("time_last_update_utc",
                                "Unknown");

                preferences.edit()
                        .putString("rates",
                                receivedRates.toString())
                        .putString("updated", updateTime)
                        .apply();

                runOnUiThread(() -> {
                    rates = receivedRates;
                    lastUpdated = updateTime;

                    statusText.setText(
                            "ONLINE — exchange rates refreshed");

                    updatedText.setText(
                            "Last API update: " + lastUpdated);

                    convertAmount();
                    finishLoading();
                });

            } catch (Exception e) {

                runOnUiThread(() -> {
                    if (rates != null) {
                        statusText.setText(
                                "OFFLINE — using cached reference rates");
                    } else {
                        statusText.setText(
                                "Unable to load rates. Check your internet.");
                    }

                    finishLoading();
                });

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void finishLoading() {
        loading = false;
        refreshButton.setEnabled(true);
        refreshButton.setText("REFRESH EXCHANGE RATES");
    }

    private void convertAmount() {

        if (rates == null) {
            resultText.setText(
                    "Waiting for exchange rates...");
            return;
        }

        try {
            String input = amountInput.getText()
                    .toString().trim();

            if (input.isEmpty()) {
                resultText.setText("Enter an amount");
                return;
            }

            double amount = Double.parseDouble(input);

            if (amount < 0 || !Double.isFinite(amount)) {
                resultText.setText("Enter a valid amount");
                return;
            }

            String from =
                    currencies[fromSpinner.getSelectedItemPosition()];

            String to =
                    currencies[toSpinner.getSelectedItemPosition()];

            double fromRate = rates.optDouble(from, -1);
            double toRate = rates.optDouble(to, -1);

            if (fromRate <= 0 || toRate <= 0) {
                resultText.setText(
                        "Currency rate unavailable");
                return;
            }

            double converted =
                    (amount / fromRate) * toRate;

            DecimalFormat format =
                    new DecimalFormat("#,##0.00");

            resultText.setText(
                    to + " " + format.format(converted));

            rateText.setText(
                    "1 " + from + " = "
                    + format.format(toRate / fromRate)
                    + " " + to);

        } catch (Exception e) {
            resultText.setText("Enter a valid amount");
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
