package com.example.whisper;

/** Сигнал от сервера к клиенту (одиночная игра: одна JVM). 0 = нет, 1/2/3/4 = номер концовки. */
public final class EndingState {
    public static volatile int pending;
    private EndingState() {}
}
