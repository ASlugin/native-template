package org.example;

public class Main {

    interface Example {

        double calculate(int a, double b, float c);

        long identity64(long value);

        float half(float value);

        @NativeName("store_value")
        void storeValue(int value);

        @NativeName("read_value")
        int readValue();
    }

    public static void main(String[] args) {
        String path = System.getProperty("example.library");
        System.out.println("Test library: " + path);
        Example example = Native.load(path, Example.class);
        System.out.println("calculate(2, 3.5, 4.0f) = " + example.calculate(2, 3.5, 4.0f));
        System.out.println("identity64(5000000000) = " + example.identity64(5_000_000_000L));
        System.out.println("half(-2.5f) = " + example.half(-2.5f));

        example.storeValue(42);
        System.out.println("readValue() after storeValue(42) = " + example.readValue());
    }
}
