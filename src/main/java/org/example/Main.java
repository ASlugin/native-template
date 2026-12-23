package org.example;

public class Main {
    interface Example {
        double calculate(int a, double b, float c);
    }

    public static void main(String[] args) {
        String path = System.getProperty("example.library");
        System.out.println("Тестовая библиотека: " + path);
        Example example = Native.load(path, Example.class);
        System.out.println("calculate(2, 3.5, 4.0f) = " + example.calculate(2, 3.5, 4.0f));
    }
}
