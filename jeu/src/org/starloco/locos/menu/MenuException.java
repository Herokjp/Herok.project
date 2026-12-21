package org.starloco.locos.menu;

/** Refus explique a l'utilisateur : le message est affiche tel quel dans le menu. */
class MenuException extends RuntimeException {
    final int status;

    MenuException(int status, String message) {
        super(message, null, false, false);
        this.status = status;
    }

    MenuException(String message) {
        this(409, message);
    }
}
