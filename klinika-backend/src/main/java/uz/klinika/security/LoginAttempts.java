package uz.klinika.security;

/** Xato login urinishlari hisobi qayerda saqlanishi: xotirada yoki Redis'da. */
public interface LoginAttempts {

    int failures(String key);

    void recordFailure(String key);

    void reset(String key);
}
