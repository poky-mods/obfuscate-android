package com.example.obfuscate.test;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

import com.example.obfuscate.test.core.Calculator;
import com.example.obfuscate.test.core.SecretMessage;
import com.example.obfuscate.test.model.User;
import com.example.obfuscate.test.ui.StatusFormatter;

/** The only manifest-referenced class, therefore excluded from renaming. */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Calculator calculator = new Calculator(7);
        SecretMessage message = new SecretMessage();
        User user = new User("tester", 5);

        String status = StatusFormatter.format(calculator.combine(2, 3))
                + "\n" + message.reveal()
                + "\n" + message.choose(calculator.isEven(4))
                + "\n" + user.display()
                + "\n" + StatusFormatter.decorate(String.valueOf(user.boosted()));

        TextView view = findViewById(R.id.status);
        view.setText(status);
    }
}
