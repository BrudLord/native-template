package org.example.fixtures;

import org.example.NativeName;

public interface ExampleLibrary {
    double calculate(int a, double b, float c);

    long identity64(long value);

    float half(float value);

    @NativeName("store_value")
    void storeValue(int value);

    @NativeName("read_value")
    int readValue();
}
