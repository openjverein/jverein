Warning: truncated output (original token count: 7326)
Total output lines: 914

/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/

package de.jost_net.JVerein;

import java.io.File;
import java.io.Serializable;
import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.text.DecimalFormat;
import java.text.ParseException;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;

import de.jost_net.JVerein.Variable.RechnungVar;
import de.jost_net.JVerein.io.MailSender.IMAPCopyData;
import de.jost_net.JVerein.keys.AbstractInputAuswahl;
import de.jost_net.JVerein.keys.Altermodel;
import de.jost_net.JVerein.keys.ArbeitsstundenModel;
import de.jost_net.JVerein.keys.Beitragsmodel;
import de.jost_net.JVerein.keys.SepaMandatIdSource;
import de.jost_net.JVerein.rmi.Beitragsgruppe;
import de.jost_net.JVerein.rmi.Einstellung;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.jost_net.JVerein.server.EinstellungImpl;
import de.jost_net.JVerein.server.Util;
import de.jost_net.JVerein.util.JVBigDecimalFormat;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.JVDecimalFormat;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.jameica.hbci.rmi.HBCIDBService;
import de.willuhn.jameica.security.Wallet;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

/**
 * Diese Klasse speichert einige Einstellungen für dieses Plugin.
 * 
 * @author Heiner Jostkleigrewe
 */
public class Einstellungen
{

  private static JVereinDBService db;

  private static Settings settings;

  /**
   * Verschlüsselte Datei für besonders sensible Daten (Passwörter)
   */
  private static Wallet wallet = null;

  /**
   * Our decimal formatter.
   */
  public final static JVDecimalFormat DECIMALFORMAT = new JVDecimalFormat(
      "###,##0.00");

  /**
   * Our bigdecimal formatter. Er zeigt immer zwei Nachkommastellen an, auch
   * wenn sie 0 sind
   */
  public final static JVBigDecimalFormat BIGDECIMALFORMAT = new JVBigDecimalFormat(
      "###,##0.00");

  /**
   * Our bigdecimal formatter. Er zeigt keine Nachkommastellen an, welche 0 sind
   */
  public final static JVBigDecimalFormat BIGDECIMALINTFORMAT = new JVBigDecimalFormat(
      "###,###.##");

  /**
   * Int formatter.
   */
  public final static DecimalFormat INTFORMAT = new DecimalFormat(
      "###,###,###");

  /**
   * Our currency name.
   */
  public final static String CURRENCY = "EUR";

  public static Date NODATE = new Date();

  public final static String ZUSATZFELD_PRE = "mitglied_zusatzfeld_";

  public final static String LESEFELD_PRE = "mitglied_lesefelder_";

  private static HashMap<String, String> cache = new HashMap<>();

  private static long loadtime;

  /**
   * Timeout nach dem die Einstellungen neu geladen werden in sekunden
   */
  private static long TIMEOUT = 60;

  static
  {
    Calendar cal = Calendar.getInstance();
    cal.set(Calendar.YEAR, 1900);
    cal.set(Calendar.MONTH, Calendar.JANUARY);
    cal.set(Calendar.DAY_OF_MONTH, 1);
    cal.set(Calendar.HOUR, 0);
    cal.set(Calendar.MINUTE, 0);
    cal.set(Calendar.SECOND, 0);
    cal.set(Calendar.MILLISECOND, 0);
    NODATE.setTime(cal.getTimeInMillis());
    DECIMALFORMAT.setMinimumFractionDigits(2);
    DECIMALFORMAT.setMaximumFractionDigits(2);
  }

  /**
   * Settings in die lokale Settings Datei schreiben (nicht in der DB)
   * 
   * @param key
   *          der Settings-Key
   * @param value
   *          der zu speichernde Wert
   */
  public static void setSettingBoolean(String key, boolean value)
  {
    loadSettings();
    settings.setAttribute(key, value);
  }

  /**
   * Liest die Settings aus der lokalen Datei.
   * 
   * @param key
   *          der Settings-Key
   * @param def
   *          Standardwert, falls Settings-Key nicht vorhanden.
   */
  public static boolean getSettingBoolean(String key, boolean def)
  {
    loadSettings();
    return settings.getBoolean(key, def);
  }

  /**
   * Settings in die lokale Settings Datei schreiben (nicht in der DB)
   * 
   * @param key
   *          der Settings-Key
   * @param value
   *          der zu speichernde Wert
   */
  public static void setSettingInt(String key, int value)
  {
    loadSettings();
    settings.setAttribute(key, value);
  }

  /**
   * List die Settings aus der lokalen Datei.
   * 
   * @param key
   *          der zu lesende Settings-Key
   * @param def
   *          Standardwert, falls Settings-Key nicht vorhanden.
   */
  public static int getSettingInt(String key, int def)
  {
    loadSettings();
    return settings.getInt(key, def);
  }

  /**
   * Alle Einstellungen (key, Type, Default)
   */
  public enum Property
  {
    // Allgemein
    NAME("name", String.class,
        "Vereinsname fehlt! Unter Administration | Einstellungen erfassen."),
    STRASSE("strasse", String.class, ""),
    PLZ("plz", String.class, ""),
    ORT("ort", String.class, ""),
    STAAT("staat", String.class, "DE"),
    BIC("bic", String.class, ""),
    IBAN("iban", String.class, ""),
    GLAEUBIGERID("glaeubigerid", String.class, ""),
    USTID("ustid", String.class, ""),
    GEBURTSDATUMPFLICHT("geburtsdatumpflicht", Boolean.class, "1"),
    NICHTMITGLIEDGEBURTSDATUMPFLICHT("nichtmitgliedgeburtsdatumpflicht",
        Boolean.class, "0"),
    EINTRITTSDATUMPFLICHT("eintrittsdatumpflicht", Boolean.class, "1"),
    NICHTMITGLIEDPFLICHTEIGENSCHAFTEN("nichtmitgliedpflichteigenschaften",
        Boolean.class, "1"),
    JMITGLIEDPFLICHTEIGENSCHAFTEN("jmitgliedpflichteigenschaften",
        Boolean.class, "1"),
    JNICHTMITGLIEDPFLICHTEIGENSCHAFTEN("jnichtmitgliedpflichteigenschaften",
        Boolean.class, "1"),

    // Anzeige
    ABWEICHENDEZAHLER("abweichendezahler", Boolean.class, "1"),
    STERBEDATUM("sterbedatum", Boolean.class, "0"),
    KOMMUNIKATIONSDATEN("kommunikationsdaten", Boolean.class, "1"),
    SEKUNDAEREBEITRAGSGRUPPEN("sekundaerebeitragsgruppen", Boolean.class, "0"),
    ZUKUENFTIGEBEITRAGSGRUPPEN("zukuenftigebeitragsgruppen", Boolean.class,
        "1"),
    ZUSATZBETRAG("zusatzabbuchung", Boolean.class, "0"),
    VERMERKE("vermerke", Boolean.class, "1"),
    WIEDERVORLAGE("wiedervorlage", Boolean.class, "0"),
    LEHRGAENGE("lehrgaenge", Boolean.class, "0"),
    JURISTISCHEPERSONEN("juristischepersonen", Boolean.class, "0"),
    MITGLIEDFOTO("mitgliedfoto", Boolean.class, "0"),
    FAMILIENBEITRAG("familienbeitrag", Boolean.class, "0"),
    ANLAGENKONTEN("anlagenkonten", Boolean.class, "0"),
    RUECKLAGENKONTEN("ruecklagenkonten", Boolean.class, "0"),
    VERBINDLICHKEITEN_FORDERUNGEN("verbindlichkeitenforderungen", Boolean.class,
        "0"),
    MITTELVERWENDUNG("mittelverwendung", Boolean.class, "0"),
    JAHRESVERGLEICHANZEIGEN("jahresvergleichanzeigen", Boolean.class, "1"),
    PROJEKTEANZEIGEN("projekteanzeigen", Boolean.class, "0"),
    JAHRESVERGLEICHHORIZONT("jahresvergleichhorizont", Integer.class, "10"),
    SPENDENBESCHEINIGUNGENANZEIGEN("spendenbescheinigungenanzeigen",
        Boolean.class, "0"),
    RECHNUNGENANZEIGEN("rechnungenanzeigen", Boolean.class, "0"),
    WIRTSCHAFTSPLANANZEIGEN("wirtschaftsplananzeigen", Boolean.class, "0"),
    // Anzeige 2.Spalte
    USELESEFELDER("uselesefelder", Boolean.class, "0"),
    USEZUSATZFELDER("usezusatzfelder", Boolean.class, "0"),
    ZUSATZADRESSEN("zusatzadressen", Boolean.class, "0"),
    AUSLANDSADRESSEN("auslandsadressen", Boolean.class, "0"),
    ARBEITSEINSATZ("arbeitseinsatz", Boolean.class, "0"),
    DOKUMENTENSPEICHERUNG("dokumentenspeicherung", Boolean.class, "0"),
    DOKUMENTSPEICHERUNG_MESSAGING("dokumentspeicherung_messaging",
        Boolean.class, "0"),
    INDIVIDUELLEBEITRAEGE("individuellebeitraege", Boolean.class, "0"),
    EXTERNEMITGLIEDSNUMMER("externemitgliedsnummer", Boolean.class, "0"),
    MITGLIEDSNUMMERANZEIGEN("nummeranzeigen", Boolean.class, "0"),
    SUMMENANLAGENKONTO("summenanlagenkonto", Boolean.class, "0"),
    LEERESPALTE("leerespalte", Boolean.class,
        System.getProperty("os.name").toLowerCase().indexOf("windows") != -1
            ? "0"
            : "1"),

    // Felder unten
    ALTERSMODEL("altermodel", Integer.class,
        ((Integer) Altermodel.AKTUELLES_DATUM).toString()),
    BUCHUNGBUCHUNGSARTAUSWAHL("buchungbuchungsartauswahl", Integer.class,
        ((Integer) AbstractInputAuswahl.SearchInput).toString()),
    BUCHUNGSARTSORT("buchungsartsort", Integer.class, "1"),
    BUCHUNGSARTANZEIGE("buchungsartanzeige", Integer.class, "1"),
    MITGLIEDAUSWAHL("mitgliedauswahl", Integer.class,
        ((Integer) AbstractInputAuswahl.SearchInput).toString()),
    AFAINJAHRESABSCHLUSS("afainjahresabschluss", Boolean.class, "1"),
    UNTERDRUECKUNGOHNEBUCHUNG("unterdrueckungohnebuchung", Boolean.class, "1"),
    UNTERDRUECKUNGKONTEN("unterdrueckungkonten", Integer.class, "2"),
    UNTERDRUECKUNGLAENGE("unterdrueckunglaenge", Integer.class, "0"),

    // Abrechnung
    BEITRAGSMODEL("beitragsmodel", Integer.class,
        ((Integer) Beitragsmodel.GLEICHERTERMINFUERALLE.getKey()).toString()),
    ZAHLUNGSRHYTMUS("zahlungsrhytmus", Integer.class, "1…2326 tokens truncated…eine
        // Migration notwendig.
        wallet = new Wallet(EinstellungImpl.class);
      }
      catch (Exception e)
      {
        Logger.error("Erstellen des Wallet-Objekts fehlgeschlagen", e);
        throw new IllegalStateException("Wallet nicht verfügbar", e);
      }
    }
  }

  /**
   * Setzt die Einstellung und speichert sie direkt in der DB. Falls meherer
   * Einstellungen gespeicher werden, sollte eine Transaction verwendet werden.
   * 
   * @param prop
   *          die Einstellung
   * @param value
   *          der neue Wert
   * @throws ApplicationException
   * @throws RemoteException
   */
  public static void setEinstellung(Property prop, Object value)
      throws ApplicationException, RemoteException
  {
    if (value != null && !value.getClass().isAssignableFrom(prop.getType()))
    {
      String text = "Einstellung hat den falschen Type. Eigenschaft: "
          + prop.getKey() + " Type:" + value.getClass() + " Statt Type:"
          + prop.getType();
      Logger.error(text);
      throw new ApplicationException(text);
    }

    DBIterator<Einstellung> einstellungIt = getDBService()
        .createList(Einstellung.class);
    einstellungIt.addFilter("name = ?", prop.getKey());
    Einstellung e;
    if (einstellungIt.hasNext())
    {
      e = einstellungIt.next();
    }
    else
    {
      // Neue Einstellung erstellen
      e = (Einstellung) getDBService().createObject(Einstellung.class, null);
      e.setKey(prop.getKey());
    }
    if (value instanceof Date)
    {
      value = new JVDateFormatTTMMJJJJ().format((Date) value);
    }
    e.setValue(value);
    e.store();

    // Cache aktualisieren
    cache.put(prop.getKey(), value == null ? null : value.toString());
  }

  /**
   * Die Mailsignatur holen
   * 
   * @param separator
   *          wenn true wird der Separator (-- \n) automatisch eingefügt wenn
   *          noch nicht vorhanden
   * @return die Signatur
   * @throws RemoteException
   */
  public static String getMailSignatur(Boolean separator) throws RemoteException
  {
    String signatur = (String) getEinstellung(Property.MAILSIGNATUR);
    if (signatur == null || signatur.trim().length() == 0)
    {
      return "";
    }
    signatur = signatur.replace("\r\n", "\n");
    // Siehe RFC 3676, 4.3. Usenet Signature Convention
    if (separator && !signatur.startsWith("-- \n"))
    {
      return "\n-- \n" + signatur;
    }
    return signatur;
  }

  /**
   * Lädt die Einstellungen aus der DB und speichert sie in der Cache-Map
   */
  public static void loadEinstellungen() throws RemoteException
  {
    DBIterator<DBObject> einstellungen = getDBService()
        .createList(Einstellung.class);
    while (einstellungen.hasNext())
    {
      Einstellung e = (Einstellung) einstellungen.next();
      if (cache == null)
      {
        cache = new HashMap<>();
      }
      cache.put(e.getKey(), e.getValue());
    }
    loadtime = System.currentTimeMillis();
  }

  /**
   * Holt den Hibiscus DBService um auf die Hibiscus Konten etc. zugreifen zu
   * können
   * 
   * @return
   * @throws RemoteException
   */
  public static HBCIDBService getHibiscusDBService() throws RemoteException
  {
    return de.willuhn.jameica.hbci.Settings.getDBService();
  }

  /**
   * SMTP Passwort aus dem Wallet lesen.
   * 
   * @return
   * @throws RemoteException
   */
  public static String getSmtpAuthPwd() throws RemoteException
  {
    loadWallet();
    try
    {
      Serializable pwd = wallet.get("smtp_auth_pwd");
      return (String) pwd;
    }
    catch (Exception e)
    {
      String text = "Fehler beim Auslesen des SMTP-Passworts aus dem Wallet";
      Logger.error(text, e);
      throw new RemoteException(text, e);
    }
  }

  /**
   * SMTP Passwort ins Wallet schreiben.
   * 
   * @param pwd
   * @throws RemoteException
   */
  public static void setSmtpAuthPwd(String pwd) throws RemoteException
  {
    loadWallet();
    try
    {
      wallet.set("smtp_auth_pwd", pwd);
    }
    catch (Exception e)
    {
      String text = "Fehler beim Schreiben des SMTP-Passworts in das Wallet";
      Logger.error(text, e);
      throw new RemoteException(text, e);
    }
  }

  /**
   * IMAP Passwort aus dem Wallet lesen.
   * 
   * @return
   * @throws RemoteException
   */
  public static String getImapAuthPwd() throws RemoteException
  {
    loadWallet();
    try
    {
      Serializable pwd = wallet.get("imap_auth_pwd");
      return (String) pwd;
    }
    catch (Exception e)
    {
      String text = "Fehler beim Auslesen des IMAP-Passworts aus dem Wallet";
      Logger.error(text, e);
      throw new RemoteException(text, e);
    }
  }

  /**
   * IMAP Passwort ins Wallet schreiben.
   * 
   * @param pwd
   * @throws RemoteException
   */
  public static void setImapAuthPwd(String pwd) throws RemoteException
  {
    loadWallet();
    try
    {
      wallet.set("imap_auth_pwd", pwd);
    }
    catch (Exception e)
    {
      String text = "Fehler beim Schreiben des IMAP-Passworts in das Wallet";
      Logger.error(text, e);
      throw new RemoteException(text, e);
    }
  }

  /**
   * H2 Datenbankpasswort aus dem Wallet lesen.
   */
  public static String getH2DatabasePassword() throws RemoteException
  {
    loadWallet();
    try
    {
      Serializable pwd = wallet.get("h2_database_pwd");
      return (String) pwd;
    }
    catch (Exception e)
    {
      String text = "Fehler beim Auslesen des H2-Datenbankpassworts";
      Logger.error(text, e);
      throw new RemoteException(text, e);
    }
  }

  /**
   * H2 Datenbankpasswort im Wallet speichern.
   */
  public static void setH2DatabasePassword(String pwd) throws RemoteException
  {
    loadWallet();
    try
    {
      wallet.set("h2_database_pwd", pwd);
    }
    catch (Exception e)
    {
      String text = "Fehler beim Speichern des H2-Datenbankpassworts";
      Logger.error(text, e);
      throw new RemoteException(text, e);
    }
  }

  /**
   * Small helper function to get the database service.
   * 
   * @return db service.
   * @throws RemoteException
   */
  public static JVereinDBService getDBService() throws RemoteException
  {
    if (db != null)
      return db;

    try
    {
      // We have to ask Jameica's ServiceFactory.
      // If we are running in Client/Server mode and we are the
      // client, the factory returns the remote dbService from the
      // Jameica server.
      // The name and class of the service is defined in plugin.xml
      db = (JVereinDBService) Application.getServiceFactory()
          .lookup(JVereinPlugin.class, "database");
      return db;
    }
    catch (Exception e)
    {
      throw new RemoteException("error while getting database service", e);
    }
  }

  /**
   * Prüft, ob es der Erste Start von JVerein ist
   * 
   * @return
   */
  public static boolean isFirstStart()
  {
    boolean beigen = false;
    boolean bbeitragsgruppe = false;
    try
    {
      DBIterator<Einstellung> st = getDBService().createList(Einstellung.class);
      if (st.size() > 0)
      {
        beigen = true;
      }
      DBIterator<Beitragsgruppe> bg = getDBService()
          .createList(Beitragsgruppe.class);
      if (bg.size() > 0)
      {
        bbeitragsgruppe = true;
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler", e);
    }
    return !beigen || !bbeitragsgruppe;
  }

  /**
   * Get the IMAP folder copy data from Einstellungen
   * 
   * @return IMAP copy data
   * @throws RemoteException
   * @throws ApplicationException
   */
  public static IMAPCopyData getImapCopyData()
      throws RemoteException, ApplicationException
  {
    IMAPCopyData imapCopyData = new IMAPCopyData(
        (Boolean) getEinstellung(Property.COPYTOIMAPFOLDER),
        (String) getEinstellung(Property.IMAPAUTHUSER), getImapAuthPwd(),
        (String) getEinstellung(Property.IMAPHOST),
        (String) getEinstellung(Property.IMAPPORT),
        (Boolean) getEinstellung(Property.IMAPSSL),
        (Boolean) getEinstellung(Property.IMAPSTARTTLS),
        (String) getEinstellung(Property.IMAPSENTFOLDER));
    return imapCopyData;
  }

  // Wird für Tests gebraucht um DBService zu umgehen, bisher nur in MitgliedMap
  // verwendet
  // TODO Sollte wieder entfernt werden, sobald die Map ohne DBService
  // funktioniert
  public static boolean isTest()
  {
    return false;
  }

  public static String getBelegKontoVerzeichnis()
  {
    loadSettings();
    return settings.getString("kontoDokumentVerzeichnis",
        Einstellungen.getWorkPath() + File.separator + "Konten");
  }

  public static void setBelegKontoVerzeichnis(String value)
  {
    loadSettings();
    settings.setAttribute("kontoDokumentVerzeichnis", value);
  }

  public static String getBelegMitgliedVerzeichnis()
  {
    loadSettings();
    return settings.getString("mitgliedDokumentVerzeichnis",
        Einstellungen.getWorkPath() + File.separator + "Mitglieder");
  }

  public static void setBelegMitgliedVerzeichnis(String value)
  {
    loadSettings();
    settings.setAttribute("mitgliedDokumentVerzeichnis", value);
  }

  public static String getBelegBuchungVerzeichnis()
  {
    loadSettings();
    return settings.getString("buchungDokumentVerzeichnis",
        Einstellungen.getWorkPath() + File.separator + "Buchungen");
  }

  public static void setBelegBuchungVerzeichnis(String value)
  {
    loadSettings();
    settings.setAttribute("buchungDokumentVerzeichnis", value);
  }

  public static String getBelegAllgemeinVerzeichnis()
  {
    loadSettings();
    return settings.getString("belegAllgemeinVerzeichnis",
        Einstellungen.getWorkPath() + File.separator + "Allgemein");
  }

  public static void setBelegeAllgemeinVerzeichnis(String value)
  {
    loadSettings();
    settings.setAttribute("belegAllgemeinVerzeichnis", value);
  }

  private static String getWorkPath()
  {
    return Application.getPluginLoader().getPlugin(JVereinPlugin.class)
        .getResources().getWorkPath();
  }

}
