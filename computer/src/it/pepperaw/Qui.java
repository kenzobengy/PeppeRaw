package it.pepperaw;
final class Qui { private Qui(){} static final boolean PC=true; static final String PACCHETTO=System.getProperty("os.name").startsWith("Mac")?System.getProperty("os.arch").equals("aarch64")?"_Mac_AppleSilicon.dmg":"_Mac_Intel.dmg":"_Windows.msi"; }
