package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.RemoteException;
import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.JVereinPlugin;
import de.jost_net.JVerein.keys.Adressblatt;
import de.jost_net.JVerein.keys.Ausgabeart;
import de.jost_net.JVerein.keys.HerkunftSpende;
import de.jost_net.JVerein.keys.Spendenart;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Spendenbescheinigung;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.jameica.plugin.Manifest;
import de.willuhn.jameica.plugin.PluginLoader;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Settings;
import de.willuhn.util.ApplicationException;

class SpendenbescheinigungAusgabeTest
{
  @TempDir
  Path directory;

  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void standardformularEnthaeltSteuerangaben(boolean vorlaeufig) throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class);
        MockedStatic<Application> application = Mockito.mockStatic(Application.class))
    {
      PluginLoader pluginLoader = mock(PluginLoader.class);
      JVereinPlugin plugin = mock(JVereinPlugin.class);
      doReturn(new Manifest(new File("plugin.xml").getAbsoluteFile())).when(plugin).getManifest();
      when(pluginLoader.getPlugin(JVereinPlugin.class)).thenReturn(plugin);
      application.when(Application::getPluginLoader).thenReturn(pluginLoader);

      setzeAussteller(einstellungen);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STAAT)).thenReturn("DE");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.IBAN)).thenReturn("");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BIC)).thenReturn("");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.TABELLEN_HEADER_TRANSPARENT)).thenReturn(false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.TABELLEN_ZELLEN_TRANSPARENT)).thenReturn(false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.MITGLIEDSBETRAEGE)).thenReturn(false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.UNTERSCHRIFTDRUCKEN)).thenReturn(false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt Musterstadt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123/456/789");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-06-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(vorlaeufig);
      if (!vorlaeufig)
      {
        einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON))
            .thenReturn(Date.valueOf("2022-01-01"));
        einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS))
            .thenReturn(Date.valueOf("2024-12-31"));
      }

      Buchung buchung = mock(Buchung.class);
      when(buchung.getVerzicht()).thenReturn(false);
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getID()).thenReturn("1");
      when(spb.getBuchungen()).thenReturn(List.of(buchung));
      when(spb.getSpendenart()).thenReturn(Spendenart.GELDSPENDE);
      when(spb.getBetrag()).thenReturn(new BigDecimal("123.45"));
      when(spb.getZeile1()).thenReturn("Herr");
      when(spb.getZeile2()).thenReturn("Max Mustermann");
      when(spb.getZeile3()).thenReturn("Musterstraße 2");
      when(spb.getZeile4()).thenReturn("12345 Musterstadt");
      when(spb.getZeile5()).thenReturn("");
      when(spb.getZeile6()).thenReturn("");
      when(spb.getZeile7()).thenReturn("");
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-05-01"));
      when(spb.getZeitraumBis()).thenReturn(Date.valueOf("2024-05-01"));
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-02"));
      when(spb.getUnterlagenWertermittlung()).thenReturn(false);
      when(spb.getHerkunftSpende()).thenReturn(HerkunftSpende.KEINEANGABEN);

      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT);
      Path datei = directory.resolve("spendenbescheinigung.pdf");
      ausgabe.createPDF(null, null, datei.toFile(), spb);
      ausgabe.closeDocument(null, spb);

      PdfReader reader = new PdfReader(Files.readAllBytes(datei));
      StringBuilder inhalt = new StringBuilder();
      try
      {
        for (int seite = 1; seite <= reader.getNumberOfPages(); seite++)
        {
          inhalt.append(PdfTextExtractor.getTextFromPage(reader, seite)).append('\n');
        }
      }
      finally
      {
        reader.close();
      }
      String text = inhalt.toString().replaceAll("-\\s+", "").replaceAll("\\s+", " ");
      assertTrue(text.contains("Verein, Straße 1, 12345 Ort"), text);
      assertTrue(text.contains("Max Mustermann"), text);
      assertTrue(text.contains("123,45"), text);
      assertTrue(text.contains("01.05.2024"), text);
      assertTrue(text.contains("02.01.2025"), text);
      assertTrue(text.contains("Wer vorsätzlich oder grob fahrlässig eine unrichtige Zuwendungsbestätigung "
          + "erstellt oder veranlasst, dass Zuwendungen nicht zu den in der Zuwendungsbestätigung "
          + "angegebenen steuerbegünstigten Zwecken verwendet werden, haftet für die entgangene Steuer "
          + "(§ 10b Absatz 4 EStG, § 9 Absatz 3 KStG, § 9 Nummer 5 GewStG)."), text);
      assertTrue(text.contains("Diese Bestätigung wird nicht als Nachweis für die steuerliche Berücksichtigung "
          + "der Zuwendung anerkannt, wenn das Datum des Freistellungsbescheides länger als 5 Jahre bzw. "
          + "das Datum der Feststellung der Einhaltung der satzungsmäßigen Voraussetzungen nach § 60a Abs. 1 AO "
          + "länger als 3 Jahre seit Ausstellung des Bescheides zurückliegt (§ 63 Abs. 5 AO)."), text);
      if (vorlaeufig)
      {
        assertTrue(text.contains("❑ Wir sind wegen Förderung"), text);
        assertTrue(text.contains("✕ Die Einhaltung der satzungsgemäßen Voraussetzungen nach den "
            + "§§ 51, 59, 60 und 61 AO wurde vom Finanzamt Finanzamt Musterstadt, "
            + "StNr. 123/456/789, mit Bescheid vom 01.06.2024 nach § 60a AO gesondert festgestellt. "
            + "Wir fördern nach unserer Satzung Sport."), text);
      }
      else
      {
        assertTrue(text.contains("✕ Wir sind wegen Sport nach dem Freistellungsbescheid bzw. "
            + "nach der Anlage zum Körperschaftssteuerbescheid des Finanzamtes Finanzamt Musterstadt, "
            + "StNr. 123/456/789, vom 01.06.2024 für den letzten Veranlagungszeitraum 2022 bis 2024"), text);
        assertTrue(text.contains("❑ Die Einhaltung der satzungsgemäßen Voraussetzungen"), text);
      }
    }
  }

  @Test
  void fehlendeSteuerangabenWerdenGemeldet() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected boolean checkVersendet(ArrayList<? extends DBObject> list, Ausgabeart art)
        {
          return false;
        }
      };
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getSpendenart()).thenReturn(Spendenart.SACHSPENDE);
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(spb));
      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals(
          "Einstellung \"Bescheiddatum\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Finanzamt\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("  ");
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Steuernummer\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123");
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals(
          "Einstellung \"Begünstigter Zweck\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      setzeAussteller(einstellungen);
      assertDoesNotThrow(() -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
    }
  }

  @Test
  void fehlenderVeranlagungszeitraumWirdVorDerDateinamenermittlungGemeldet() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(null);
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getSpendenart()).thenReturn(Spendenart.SACHSPENDE);
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT);
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(spb));

      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals(
          "Einstellung \"Veranlagung von\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON))
          .thenReturn(Date.valueOf("2022-01-01"));
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals(
          "Einstellung \"Veranlagung bis\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
    }
  }

  @Test
  void standardformularBenoetigtVeranlagungszeitraumNurOhneBescheidNach60a() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(null);
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected boolean checkVersendet(ArrayList<? extends DBObject> list, Ausgabeart art)
        {
          return false;
        }
      };
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getSpendenart()).thenReturn(Spendenart.SACHSPENDE);
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(spb));

      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals(
          "Einstellung \"Veranlagung von\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON))
          .thenReturn(Date.valueOf("2022-01-01"));
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals(
          "Einstellung \"Veranlagung bis\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      setzeAussteller(einstellungen);
      assertDoesNotThrow(() -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON)).thenReturn(null);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS)).thenReturn(null);
      einstellungen.clearInvocations();
      assertDoesNotThrow(() -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      einstellungen.verify(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON), never());
      einstellungen.verify(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS), never());
    }
  }

  @Test
  void individuellesFormularBenoetigtBuchungFuerGeldspende() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT);
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getFormular()).thenReturn(mock(Formular.class));
      when(spb.getSpendenart()).thenReturn(Spendenart.GELDSPENDE);
      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(new ArrayList<>(List.of(spb)), Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Der Spendenbescheinigung ist keine Buchung zugeordnet.", e.getMessage());
      when(spb.getBuchungen()).thenReturn(List.of(mock(Buchung.class)));
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(new ArrayList<>(List.of(spb)), Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Bescheiddatum\" fehlt! Bitte unter Administration->Einstellungen"
          + "->Spendenbescheinigungen eintragen.", e.getMessage());
      when(spb.getSpendenart()).thenReturn(Spendenart.SACHSPENDE);
      when(spb.getBuchungen()).thenReturn(List.of());
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(new ArrayList<>(List.of(spb)), Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Bescheiddatum\" fehlt! Bitte unter Administration->Einstellungen"
          + "->Spendenbescheinigungen eintragen.", e.getMessage());
    }
  }

  @Test
  void einstellungenWerdenVorVersandabfrageGeprueft() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null,
          Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected boolean checkVersendet(ArrayList<? extends DBObject> list,
            Ausgabeart art)
        {
          return false;
        }
      };
      Spendenbescheinigung standard = mock(Spendenbescheinigung.class);
      Spendenbescheinigung individuell = mock(Spendenbescheinigung.class);
      when(standard.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(individuell.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(standard.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(individuell.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(standard.getBetrag()).thenReturn(BigDecimal.ONE);
      when(individuell.getBetrag()).thenReturn(BigDecimal.ONE);
      when(standard.getSpendenart()).thenReturn(Spendenart.SACHSPENDE);
      when(individuell.getFormular()).thenReturn(mock(Formular.class));

      for (Spendenbescheinigung spb : List.of(standard, individuell))
      {
        ApplicationException e = assertThrows(ApplicationException.class,
            () -> ausgabe.aufbereiten(new ArrayList<>(List.of(spb)), Ausgabeart.PDF, null, null, false, false, false));
        assertEquals("Einstellung \"Bescheiddatum\" fehlt! Bitte unter Administration->Einstellungen"
            + "->Spendenbescheinigungen eintragen.", e.getMessage());
      }
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      setzeAussteller(einstellungen);
      for (Spendenbescheinigung spb : List.of(standard, individuell))
      {
        assertDoesNotThrow(() -> ausgabe.aufbereiten(new ArrayList<>(List.of(spb)),
            Ausgabeart.PDF, null, null, false, false, false));
      }
    }
  }

  @Test
  void gemischteAusgabePrueftStandardformularVorDerDateiauswahl() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected boolean checkVersendet(ArrayList<? extends DBObject> list, Ausgabeart art)
        {
          return true;
        }

        @Override
        protected String getDateiname(DBObject object) throws RemoteException
        {
          throw new RemoteException("Dateiauswahl erreicht");
        }
      };
      Spendenbescheinigung individuell = mock(Spendenbescheinigung.class);
      Spendenbescheinigung standard = mock(Spendenbescheinigung.class);
      for (Spendenbescheinigung spb : List.of(individuell, standard))
      {
        when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
        when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
        when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
        when(spb.getSpendenart()).thenReturn(Spendenart.SACHSPENDE);
      }
      when(individuell.getFormular()).thenReturn(mock(Formular.class));
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(individuell, standard));

      for (List<Spendenbescheinigung> auswahl : List.of(List.of(individuell), List.of(standard), liste))
        for (Ausgabeart art : List.of(Ausgabeart.PDF_EINZELN, Ausgabeart.MAIL))
        {
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.NAME)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.STRASSE)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.PLZ)).thenReturn(null);
          einstellungen.when(() -> Einstellungen.getEinstellung(Property.ORT)).thenReturn(null);
          for (Property property : List.of(Property.BESCHEIDDATUM, Property.VERANLAGUNGVON,
              Property.VERANLAGUNGBIS, Property.FINANZAMT, Property.STEUERNUMMER, Property.BEGUENSTIGTERZWECK,
              Property.NAME, Property.STRASSE, Property.PLZ, Property.ORT))
          {
            ApplicationException e = assertThrows(ApplicationException.class,
                () -> ausgabe.aufbereiten(new ArrayList<>(auswahl), art, null, null, false, false, true));
            String bezeichnung = switch (property)
            {
              case BESCHEIDDATUM -> "Bescheiddatum";
              case VERANLAGUNGVON -> "Veranlagung von";
              case VERANLAGUNGBIS -> "Veranlagung bis";
              case FINANZAMT -> "Finanzamt";
              case STEUERNUMMER -> "Steuernummer";
              case BEGUENSTIGTERZWECK -> "Begünstigter Zweck";
              case NAME -> "Name";
              case STRASSE -> "Straße";
              case PLZ -> "PLZ";
              case ORT -> "Ort";
              default -> throw new AssertionError(property);
            };
            String bereich = switch (property)
            {
              case NAME, STRASSE, PLZ, ORT -> "Allgemein";
              default -> "Spendenbescheinigungen";
            };
            assertEquals("Einstellung \"" + bezeichnung
                + "\" fehlt! Bitte unter Administration->Einstellungen->" + bereich + " eintragen.",
                e.getMessage());
            Object wert = switch (property)
            {
              case BESCHEIDDATUM, VERANLAGUNGVON, VERANLAGUNGBIS -> Date.valueOf("2024-01-01");
              default -> "Wert";
            };
            einstellungen.when(() -> Einstellungen.getEinstellung(property)).thenReturn(wert);
          }
          RemoteException e = assertThrows(RemoteException.class,
              () -> ausgabe.aufbereiten(new ArrayList<>(auswahl), art, null, null, false, false, true));
          assertEquals("Dateiauswahl erreicht", e.getMessage());
        }
    }
  }

  @Test
  void fehlenderAusstellerWirdGemeldet() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      setzeAussteller(einstellungen);
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected boolean checkVersendet(ArrayList<? extends DBObject> list, Ausgabeart art)
        {
          return false;
        }
      };
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getSpendenart()).thenReturn(Spendenart.SACHSPENDE);
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(spb));

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.NAME)).thenReturn(Property.NAME.getDefault());
      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Name\" fehlt! Bitte unter Administration->Einstellungen->Allgemein eintragen.",
          e.getMessage());
      setzeAussteller(einstellungen);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STRASSE)).thenReturn("  ");
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Straße\" fehlt! Bitte unter Administration->Einstellungen->Allgemein eintragen.",
          e.getMessage());
    }
  }

  @Test
  void individuellesFormularMeldetFehlendenVeranlagungszeitraum() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected boolean checkVersendet(ArrayList<? extends DBObject> list, Ausgabeart art)
        {
          return true;
        }

        @Override
        protected String getDateiname(DBObject object) throws RemoteException
        {
          throw new RemoteException("Dateiauswahl erreicht");
        }
      };
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getFormular()).thenReturn(mock(Formular.class));
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(spb));

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      setzeAussteller(einstellungen);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(false);
      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Veranlagung von\" fehlt! Bitte unter Administration->Einstellungen"
          + "->Spendenbescheinigungen eintragen.", e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON))
          .thenReturn(Date.valueOf("2022-01-01"));
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Einstellung \"Veranlagung bis\" fehlt! Bitte unter Administration->Einstellungen"
          + "->Spendenbescheinigungen eintragen.", e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS))
          .thenReturn(Date.valueOf("2024-01-01"));
      RemoteException dateiauswahl = assertThrows(RemoteException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Dateiauswahl erreicht", dateiauswahl.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON)).thenReturn(null);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS)).thenReturn(null);
      dateiauswahl = assertThrows(RemoteException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Dateiauswahl erreicht", dateiauswahl.getMessage());
    }
  }

  private void setzeAussteller(MockedStatic<Einstellungen> einstellungen)
  {
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.NAME)).thenReturn("Verein");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.STRASSE)).thenReturn("Straße 1");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.PLZ)).thenReturn("12345");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.ORT)).thenReturn("Ort");
  }

  @Test
  void fehlendeDatenWerdenVorDerAusgabeBenannt() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected boolean checkVersendet(ArrayList<? extends DBObject> list, Ausgabeart art)
        {
          return false;
        }
      };
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(spb));

      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Datum der Spendenbescheinigung fehlt.", e.getMessage());
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Spendendatum der Spendenbescheinigung fehlt.", e.getMessage());
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Betrag der Spendenbescheinigung fehlt.", e.getMessage());
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getSpendenart()).thenReturn(Spendenart.GELDSPENDE);
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Der Spendenbescheinigung ist keine Buchung zugeordnet.", e.getMessage());

      Buchung buchung = mock(Buchung.class);
      Buchung buchung2 = mock(Buchung.class);
      when(spb.getBuchungen()).thenReturn(List.of(buchung, buchung2));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.SPENDENBESCHEINIGUNGPRINTBUCHUNGSART))
          .thenReturn(true);
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Bei einer Buchung der Spendenbescheinigung fehlt die Buchungsart.", e.getMessage());
      when(buchung.getBuchungsart()).thenReturn(mock(Buchungsart.class));
      when(buchung2.getBuchungsart()).thenReturn(mock(Buchungsart.class));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      setzeAussteller(einstellungen);
      assertDoesNotThrow(() -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      when(buchung.getBuchungsart()).thenReturn(null);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.SPENDENBESCHEINIGUNGPRINTBUCHUNGSART))
          .thenReturn(false);
      assertDoesNotThrow(() -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
    }
  }
}
