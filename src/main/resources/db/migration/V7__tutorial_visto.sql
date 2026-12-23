-- Tutorial guiado: se muestra solo la primera vez que la persona entra al inicio.
-- Las cuentas que ya existían lo ven también una vez, para conocer lo nuevo.
ALTER TABLE usuarios ADD COLUMN tutorial_visto BOOLEAN NOT NULL DEFAULT FALSE;
