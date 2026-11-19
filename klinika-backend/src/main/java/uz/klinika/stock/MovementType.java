package uz.klinika.stock;

public enum MovementType {
    RECEIPT,    // kirim
    DISPENSE,   // bemorga berildi / sarflandi
    WRITE_OFF,  // hisobdan chiqarildi (muddati o'tgan, singan)
    ADJUST      // inventarizatsiya tuzatishi
}
