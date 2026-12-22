package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.Adressblatt;
import de.jost_net.JVerein.keys.Ausgabeart;
import de.jost_net.JVerein.keys.Spendenart;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Spendenbescheinigung;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.jameica.system.Settings;
import de.willuhn.util.ApplicationException;

class SpendenbescheinigungAusgabeTest
{
  @TempDir
  Path directory;

  @Test
  void standardformularBenoetigtBescheiddatum() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null,
          Adressblatt.OHNE_ADRESSBLATT);
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
      assertEquals(
          "Einstellung \"Bescheiddatum\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM))
          .thenReturn(Date.valueOf("2024-01-01"));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      e = assertThrows(ApplicationException.class, () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
      assertEquals("Einstellung \"Finanzamt\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.FINANZAMT)).thenReturn("Finanzamt");
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("  ");
      e = assertThrows(ApplicationException.class, () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
      assertEquals("Einstellung \"Steuernummer\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER)).thenReturn("123");
      e = assertThrows(ApplicationException.class, () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
      assertEquals(
          "Einstellung \"Begünstigter Zweck\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BEGUENSTIGTERZWECK)).thenReturn("Sport");
      setzeAussteller(einstellungen);
      assertThrows(IOException.class,
          () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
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
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT);
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);

      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
      assertEquals(
          "Einstellung \"Veranlagung von\" fehlt! Bitte unter Administration->Einstellungen"
              + "->Spendenbescheinigungen eintragen.",
          e.getMessage());

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON))
          .thenReturn(Date.valueOf("2022-01-01"));
      e = assertThrows(ApplicationException.class, () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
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
      assertThrows(IOException.class, () -> ausgabe.createPDF(null, null, directory.toFile(), spb));

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON)).thenReturn(null);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS)).thenReturn(null);
      einstellungen.clearInvocations();
      assertThrows(IOException.class, () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
      einstellungen.verify(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON), never());
      einstellungen.verify(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS), never());
    }
  }

  @Test
  void individuellesFormularBenoetigtKeinBescheiddatum() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null,
          Adressblatt.OHNE_ADRESSBLATT)
      {
        @Override
        protected Map<String, Object> getMap(DBObject object)
        {
          return Map.of();
        }
      };
      ausgabe.createPDF(mock(Formular.class), mock(FormularAufbereitung.class),
          directory.toFile(), mock(Spendenbescheinigung.class));
      einstellungen.verify(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM),
          never());
    }
  }

  @Test
  void abgebrocheneAusgabePrueftBescheiddatumNicht() throws Exception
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
        assertDoesNotThrow(() -> ausgabe.aufbereiten(new ArrayList<>(List.of(spb)),
            Ausgabeart.PDF, null, null, false, false, false));
      }
      einstellungen.verify(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM),
          never());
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
        protected String getDateiname(DBObject object) throws ApplicationException
        {
          throw new ApplicationException("Dateiauswahl erreicht");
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
              () -> ausgabe.aufbereiten(liste, art, null, null, false, false, true));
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
        ApplicationException e = assertThrows(ApplicationException.class,
            () -> ausgabe.aufbereiten(liste, art, null, null, false, false, true));
        assertEquals("Dateiauswahl erreicht", e.getMessage());
      }

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.BESCHEIDDATUM)).thenReturn(null);
      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(new ArrayList<>(List.of(individuell)),
              Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Dateiauswahl erreicht", e.getMessage());
    }
  }

  @Test
  void standardformularErkenntFehlendenAussteller() throws Exception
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
      SpendenbescheinigungAusgabe ausgabe = new SpendenbescheinigungAusgabe(null, Adressblatt.OHNE_ADRESSBLATT);
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);

      einstellungen.when(() -> Einstellungen.getEinstellung(Property.NAME)).thenReturn(Property.NAME.getDefault());
      ApplicationException e = assertThrows(ApplicationException.class,
          () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
      assertEquals("Einstellung \"Name\" fehlt! Bitte unter Administration->Einstellungen->Allgemein eintragen.",
          e.getMessage());
      setzeAussteller(einstellungen);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.STRASSE)).thenReturn("  ");
      e = assertThrows(ApplicationException.class, () -> ausgabe.createPDF(null, null, directory.toFile(), spb));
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
        protected String getDateiname(DBObject object) throws ApplicationException
        {
          throw new ApplicationException("Dateiauswahl erreicht");
        }
      };
      Spendenbescheinigung spb = mock(Spendenbescheinigung.class);
      when(spb.getBescheinigungsdatum()).thenReturn(Date.valueOf("2025-01-01"));
      when(spb.getSpendedatum()).thenReturn(Date.valueOf("2024-01-01"));
      when(spb.getBetrag()).thenReturn(BigDecimal.ONE);
      when(spb.getFormular()).thenReturn(mock(Formular.class));
      ArrayList<Spendenbescheinigung> liste = new ArrayList<>(List.of(spb));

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
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Dateiauswahl erreicht", e.getMessage());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VORLAEUFIG)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGVON)).thenReturn(null);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.VERANLAGUNGBIS)).thenReturn(null);
      e = assertThrows(ApplicationException.class,
          () -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      assertEquals("Dateiauswahl erreicht", e.getMessage());
      einstellungen.verify(() -> Einstellungen.getEinstellung(Property.NAME), never());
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
      assertDoesNotThrow(() -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
      when(buchung.getBuchungsart()).thenReturn(null);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.SPENDENBESCHEINIGUNGPRINTBUCHUNGSART))
          .thenReturn(false);
      assertDoesNotThrow(() -> ausgabe.aufbereiten(liste, Ausgabeart.PDF, null, null, false, false, false));
    }
  }
}
