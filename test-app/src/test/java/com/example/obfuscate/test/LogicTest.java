package com.example.obfuscate.test;

import org.junit.Test;

import com.example.obfuscate.test.core.Calculator;
import com.example.obfuscate.test.core.SecretMessage;
import com.example.obfuscate.test.model.User;
import com.example.obfuscate.test.ui.StatusFormatter;

import static org.junit.Assert.assertEquals;

/** Documents the expected behavior that the obfuscated classes must retain. */
public class LogicTest {

    @Test
    public void calculatorKeepsArithmeticResults() {
        Calculator calculator = new Calculator(7);
        assertEquals(16, calculator.combine(2, 3));
        // (10 ^ 0x5A5A) + 123456789L = 23120 + 123456789L
        assertEquals(123479909L, calculator.checksum(10L));
        assertEquals(true, calculator.isEven(4));
        assertEquals(false, calculator.isEven(5));
    }

    @Test
    public void stringsAreStable() {
        SecretMessage message = new SecretMessage();
        assertEquals("hidden-prefix-value-42", message.reveal());
        assertEquals("enabled-path", message.choose(true));
        assertEquals("disabled-path", message.choose(false));
    }

    @Test
    public void modelAndFormatterAreStable() {
        User user = new User("tester", 5);
        assertEquals("tester:5", user.display());
        assertEquals(20, user.boosted());
        assertEquals("result=16", StatusFormatter.format(16));
        assertEquals("[20]", StatusFormatter.decorate("20"));
    }
}
