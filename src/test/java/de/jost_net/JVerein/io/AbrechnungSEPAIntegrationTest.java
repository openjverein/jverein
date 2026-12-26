package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.opentest4j.AssertionFailedError;

import com.itextpdf.text.Document;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.pdf.PdfWriter;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.JVereinPlugin;
import de.jost_net.JVerein.keys.Abrechnungsmodi;
import de.jost_net.JVerein.keys.ArtBeitragsart;
import de.jost_net.JVerein.keys.ArtBuchungsart;
import de.jost_net.JVerein.keys.Beitragsmodel;
import de.jost_net.JVerein.keys.FormularArt;
import de.jost_net.JVerein.keys.IntervallZusatzzahlung;
import de.jost_net.JVerein.keys.Monat;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.keys.Zahlungsrhythmus;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Beitragsgruppe;
import de.jost_net.JVerein.rmi.Beleg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Buchungsklasse;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Rechnung;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.jost_net.JVerein.rmi.SekundaereBeitragsgruppe;
import de.jost_net.JVerein.rmi.Steuer;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.JVerein.rmi.ZusatzbetragAbrechnungslauf;
import de.jost_net.JVerein.server.AbstractH2Test;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.jameica.plugin.Plugin;
import de.willuhn.jameica.plugin.PluginResources;
import de.willuhn.jameica.system.Application;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

class AbrechnungSEPAIntegrationTest extends AbstractH2Test
{
  private static final LocalDate STICHTAG = LocalDate.of(2026, 12, 8);

  private Konto verrechnungskonto;

  private Path arbeitsverzeichnis;

  @BeforeEach
  void vorbereiten() throws Exception
  {
    Einstellungen.setEinstellung(Property.BEITRAGSMODEL,
        Beitragsmodel.GLEICHERTERMINFUERALLE.getKey());
    Einstellungen.setEinstellung(Property.OPTIERT, false);
    Einstellungen.setEinstellung(Property.STEUERINBUCHUNG, false);
    Einstellungen.setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);
    Einstellungen.setEinstellung(Property.KEINEISTBUCHUNGBEILASTSCHRIFT, false);
    Einstellungen.setEinstellung(Property.ZUSATZBETRAGAUSGETRETENE, false);
    Einstellungen.setEinstellung(Property.GEBURTSDATUMPFLICHT, false);
    Einstellungen.setEinstellung(Property.EINTRITTSDATUMPFLICHT, false);
    Einstellungen.setEinstellung(Property.BIC, "COBADEFFXXX");
    Einstellungen.setEinstellung(Property.IBAN, "DE89370400440532013000");
    Einstellungen.setEinstellung(Property.GLAEUBIGERID, "DE98ZZZ09999999999");
    Einstellungen.setEinstellung(Property.NAME, "Testverein");

    arbeitsverzeichnis = Files.createTempDirectory("jverein-abrechnung-test");
    Plugin plugin = Application.getPluginLoader()
        .getPlugin(JVereinPlugin.class);
    PluginResources resources = mock(PluginResources.class);
    when(plugin.getResources()).thenReturn(resources);
    when(resources.getWorkPath()).thenReturn(arbeitsverzeichnis.toString());

    verrechnungskonto = (Konto) Einstellungen.getDBService()
        .createObject(Konto.class, null);
    verrechnungskonto.setNummer("100");
    verrechnungskonto.setBezeichnung("Verrechnungskonto");
    verrechnungskonto.setEroeffnung(alsDatum(STICHTAG));
    verrechnungskonto.store();
    Einstellungen.setEinstellung(Property.VERRECHNUNGSKONTOID,
        Integer.valueOf(verrechnungskonto.getID()));
  }

  @AfterEach
  void bereinigeArbeitsverzeichnis() throws Exception
  {
    if (arbeitsverzeichnis != null)
    {
      try (var dateien = Files.walk(arbeitsverzeichnis))
      {
        for (Path datei : dateien.sorted(Comparator.reverseOrder()).toList())
        {
          Files.deleteIfExists(datei);
        }
      }
    }
  }

  @Test
  void erstelltSollbuchungFuerMitgliedUndSekundaereBeitragsgruppe()
      throws Exception
  {
    Mitglied mitglied = erstelleMitglied("Mitglied", 50, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    Beitragsgruppe sekundaer = erstelleBeitragsgruppe("Zusatzgruppe", 20);
    SekundaereBeitragsgruppe zuordnung = (SekundaereBeitragsgruppe) Einstellungen
        .getDBService().createObject(SekundaereBeitragsgruppe.class, null);
    zuordnung.setMitglied(Integer.parseInt(mitglied.getID()));
    zuordnung.setBeitragsgruppe(Integer.parseInt(sekundaer.getID()));
    zuordnung.store();

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, false, true);
    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);

    Sollbuchung sollbuchung = einzigeSollbuchung();
    assertEquals(new BigDecimal("70.00"), sollbuchung.getBetrag());
    List<SollbuchungPosition> positionen = positionen(sollbuchung);
    assertEquals(2, positionen.size());
    List<BigDecimal> betraege = new ArrayList<>();
    for (SollbuchungPosition position : positionen)
    {
      betraege.add(position.getBetrag());
    }
    assertEquals(List.of(new BigDecimal("20.00"), new BigDecimal("50.00")),
        betraege.stream().sorted().toList());
    assertEquals(1, anzahl(Abrechnungslauf.class));
  }

  @Test
  void beachtetEintrittsUndAustrittsgrenzenAmStichtag() throws Exception
  {
    LocalDate stichtag = LocalDate.of(2026, 12, 8);
    erstelleMitglied("Vor Eintritt", 10, stichtag.plusDays(1), null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Eintritt am Stichtag", 10, stichtag, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Austritt vor Stichtag", 10, stichtag.minusDays(10),
        stichtag.minusDays(1), Zahlungsrhythmus.JAEHRLICH,
        Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Austritt am Stichtag", 10, stichtag.minusDays(10),
        stichtag, Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Austritt danach", 10, stichtag.minusDays(10),
        stichtag.plusDays(1), Zahlungsrhythmus.JAEHRLICH,
        Zahlungsweg.ÜBERWEISUNG);

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(stichtag), null, null, false, false);
    List<Mitglied> abrechenbareMitglieder = mitglieder(
        AbrechnungSEPA.getAbrechnenMitgliederIt(parameter));

    assertEquals(2, abrechenbareMitglieder.size());
    List<String> namen = new ArrayList<>();
    for (Mitglied mitglied : abrechenbareMitglieder)
    {
      namen.add(mitglied.getVorname());
    }
    assertEquals(List.of("Austritt danach", "Eintritt am Stichtag"),
        namen.stream().sorted().toList());
  }

  @Test
  void filtertNachEintrittsUndAustrittszeitraum() throws Exception
  {
    LocalDate stichtag = LocalDate.of(2026, 11, 1);
    LocalDate von = LocalDate.of(2026, 10, 1);
    LocalDate bis = LocalDate.of(2026, 12, 1);
    erstelleMitglied("Alt", 10, von.minusDays(1), stichtag.plusDays(10),
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Start", 10, von, stichtag.plusDays(10),
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Mitte", 10, von.plusDays(14), bis,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Ende", 10, von.plusDays(19), bis.plusDays(1),
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Neu", 10, stichtag.plusDays(1), bis,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(stichtag), alsDatum(von), alsDatum(bis), false, false);

    List<Mitglied> abrechenbareMitglieder = mitglieder(
        AbrechnungSEPA.getAbrechnenMitgliederIt(parameter));
    List<String> namen = new ArrayList<>();
    for (Mitglied mitglied : abrechenbareMitglieder)
    {
      namen.add(mitglied.getVorname());
    }
    assertEquals(List.of("Mitte", "Start"), namen.stream().sorted().toList());
  }

  @Test
  void filtertNachAbrechnungsmodusUndZahlungsrhythmus() throws Exception
  {
    Einstellungen.setEinstellung(Property.BEITRAGSMODEL,
        Beitragsmodel.MONATLICH12631.getKey());
    Mitglied monatlich = erstelleMitglied("Monatlich", 10, null, null,
        Zahlungsrhythmus.MONATLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Vierteljährlich", 10, null, null,
        Zahlungsrhythmus.VIERTELJAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleMitglied("Jährlich", 10, null, null, Zahlungsrhythmus.JAEHRLICH,
        Zahlungsweg.ÜBERWEISUNG);

    AbrechnungSEPAParam monatlichParameter = parameter(Abrechnungsmodi.MO,
        alsDatum(STICHTAG), null, null, false, false);
    List<Mitglied> nurMonatliche = mitglieder(
        AbrechnungSEPA.getAbrechnenMitgliederIt(monatlichParameter));
    assertEquals(List.of(monatlich.getID()), nurMonatliche.stream().map(m -> {
      try
      {
        return m.getID();
      }
      catch (Exception e)
      {
        throw new IllegalStateException(e);
      }
    }).toList());

    AbrechnungSEPAParam mehrereRhythmen = parameter(Abrechnungsmodi.VIMO,
        alsDatum(STICHTAG), null, null, false, false);
    assertEquals(2,
        mitglieder(AbrechnungSEPA.getAbrechnenMitgliederIt(mehrereRhythmen))
            .size());
  }

  @Test
  void erstelltLastschriftGegenbuchungUndOrdnetSollbuchungZu() throws Exception
  {
    Mitglied mitglied = erstelleMitglied("Lastschrift", 35, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);
    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, false, false);
    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);

    assertEquals(1, anzahl(Sollbuchung.class));
    assertEquals(2, anzahl(Buchung.class));
    assertEquals(1, anzahl(Lastschrift.class));
    Sollbuchung sollbuchung = einzigeSollbuchung();
    assertEquals(new BigDecimal("35.00"), sollbuchung.getBetrag());
    assertEquals(mitglied.getID(), sollbuchung.getMitglied().getID());

    DBIterator<Buchung> iterator = Einstellungen.getDBService()
        .createList(Buchung.class);
    iterator.addFilter("sollbuchung = ?", sollbuchung.getID());
    assertEquals(1, iterator.size());
    Buchung gegenbuchung = iterator.next();
    assertEquals(new BigDecimal("35.00"), gegenbuchung.getBetrag());
    assertEquals(verrechnungskonto.getID(), gegenbuchung.getKonto().getID());
    assertEquals(Long.valueOf(sollbuchung.getID()),
        gegenbuchung.getSollbuchungID());
  }

  @Test
  void uebernimmtBuchungsartSteuerUndBuchungsklasse() throws Exception
  {
    Einstellungen.setEinstellung(Property.STEUERINBUCHUNG, true);
    Einstellungen.setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, true);
    Einstellungen.setEinstellung(Property.OPTIERT, true);
    Mitglied mitglied = erstelleMitglied("Steuer und Klasse", 119, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    Buchungsklasse klasse = erstelleBuchungsklasse("Mitgliedsbeiträge");
    Buchungsart art = erstelleBuchungsart("Beitrag", ArtBuchungsart.EINNAHME);
    Buchungsart steuerArt = erstelleBuchungsart("Umsatzsteuer",
        ArtBuchungsart.EINNAHME);
    Steuer steuer = (Steuer) Einstellungen.getDBService()
        .createObject(Steuer.class, null);
    steuer.setName("19 Prozent");
    steuer.setSatz(new BigDecimal("19.00"));
    steuer.setBuchungsartId(Long.valueOf(steuerArt.getID()));
    steuer.setAktiv(true);
    steuer.store();

    Beitragsgruppe gruppe = mitglied.getBeitragsgruppe();
    gruppe.setBuchungsart(art);
    gruppe.setSteuer(steuer);
    gruppe.setBuchungsklasseId(Long.valueOf(klasse.getID()));
    gruppe.store();
    assertNotNull(gruppe.getSteuer());

    new AbrechnungSEPA().abrechnen(parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, false, false),
        mock(ProgressMonitor.class), null, null);

    Sollbuchung sollbuchung = einzigeSollbuchung();
    SollbuchungPosition position = positionen(sollbuchung).get(0);
    assertEquals(Long.valueOf(art.getID()), position.getBuchungsartId());
    assertEquals(Long.valueOf(klasse.getID()), position.getBuchungsklasseId());
    assertEquals(Long.valueOf(steuer.getID()),
        Long.valueOf(position.getSteuer().getID()));
    assertEquals(new BigDecimal("19.00"), position.getSteuersatz());
  }

  @Test
  void verarbeitetWiederkehrendeZusatzbetraegeMehrfach() throws Exception
  {
    Mitglied mitglied = erstelleMitglied("Zusatzbetrag", 0, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    LocalDate ersteFaelligkeit = STICHTAG.minusMonths(2);
    Zusatzbetrag zusatzbetrag = erstelleZusatzbetrag(mitglied, "7.50",
        ersteFaelligkeit, IntervallZusatzzahlung.MONATLICH, null);

    AbrechnungSEPAParam ersterLauf = parameter(Abrechnungsmodi.KEINBEITRAG,
        alsDatum(STICHTAG), null, null, true, false);
    new AbrechnungSEPA().abrechnen(ersterLauf, mock(ProgressMonitor.class),
        null, null);
    assertEquals(new BigDecimal("7.50"), einzigeSollbuchung().getBetrag());
    assertEquals(ersteFaelligkeit.plusMonths(1),
        lokalesDatum(ladeZusatzbetrag(zusatzbetrag).getFaelligkeit()));

    LocalDate zweiterStichtag = STICHTAG.plusMonths(1);
    AbrechnungSEPAParam zweiterLauf = parameter(Abrechnungsmodi.KEINBEITRAG,
        alsDatum(zweiterStichtag), null, null, true, false);
    new AbrechnungSEPA().abrechnen(zweiterLauf, mock(ProgressMonitor.class),
        null, null);

    assertEquals(2, anzahl(Sollbuchung.class));
    assertEquals(2, anzahl(ZusatzbetragAbrechnungslauf.class));
    assertEquals(ersteFaelligkeit.plusMonths(2),
        lokalesDatum(ladeZusatzbetrag(zusatzbetrag).getFaelligkeit()));
  }

  @Test
  void erstelltRechnungUndOrdnetDasDokumentAlsBelegZu() throws Exception
  {
    erstelleMitglied("Rechnung", 25, null, null, Zahlungsrhythmus.JAEHRLICH,
        Zahlungsweg.BASISLASTSCHRIFT);
    Formular formular = erstelleRechnungsformular();
    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, false, false);
    parameter.rechnung = true;
    parameter.rechnungsformular = formular;
    parameter.rechnungsdatum = alsDatum(STICHTAG);
    parameter.rechnungstext = "Jahresbeitrag";
    parameter.rechnungsdokumentSpeichern = true;

    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);

    assertEquals(1, anzahl(Rechnung.class));
    Sollbuchung sollbuchung = einzigeSollbuchung();
    assertNotNull(sollbuchung.getRechnung());
    assertEquals("Jahresbeitrag", sollbuchung.getRechnung().getRechnungstext());

    DBIterator<Buchung> buchungen = Einstellungen.getDBService()
        .createList(Buchung.class);
    buchungen.addFilter("sollbuchung = ?", sollbuchung.getID());
    assertEquals(1, buchungen.size());
    assertEquals(1, buchungen.next().getBelegList().size());
  }

  @Test
  void rechnetZusatzbetragFuerAusgetreteneNurBeiAktiverEinstellungAb()
      throws Exception
  {
    LocalDate austritt = STICHTAG.minusMonths(2);
    Mitglied mitglied = erstelleMitglied("Ausgetreten", 0, null, austritt,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.ÜBERWEISUNG);
    erstelleZusatzbetrag(mitglied, "12.00", STICHTAG.minusMonths(1),
        IntervallZusatzzahlung.KEIN, null);
    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.KEINBEITRAG,
        alsDatum(STICHTAG), null, null, true, false);

    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);
    assertEquals(0, anzahl(Sollbuchung.class));

    Einstellungen.setEinstellung(Property.ZUSATZBETRAGAUSGETRETENE, true);
    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);
    assertEquals(1, anzahl(Sollbuchung.class));
    assertEquals(new BigDecimal("12.00"), einzigeSollbuchung().getBetrag());
  }

  @ParameterizedTest(name = "Sollbuchungen zusammenfassen={0}, "
      + "Lastschriften zusammenfassen={1}")
  @CsvSource(delimiter = ',', textBlock = """
      false, false, 5, 5, 'Beitrag|Beitrag|Zusatzgruppe|Zusatzbetrag|Zusatzbetrag',              '2/TEST, MITGLIED A BEITRAG|2/TEST, MITGLIED A ZUSATZBETRAG|2/TEST, MITGLIED A ZUSATZGRUPPE|3/TEST, MITGLIED B BEITRAG|3/TEST, MITGLIED B ZUSATZBETRAG'
      true,  false, 4, 4, 'Beitrag|Beitrag 50.00, Zusatzgruppe 20.00|Zusatzbetrag|Zusatzbetrag', '2/TEST, MITGLIED A BEITRAG 50.00, ZUSATZGRUPPE 20.00|2/TEST, MITGLIED A ZUSATZBETRAG|3/TEST, MITGLIED B BEITRAG|3/TEST, MITGLIED B ZUSATZBETRAG'
      false, true,  5, 3, 'Beitrag|Beitrag|Zusatzgruppe|Zusatzbetrag|Zusatzbetrag',              '1/TEST, ZAHLER BEITRAG TEST, MITGLIED A 50.00, ZUSATZGRUPPE TEST, MITGLIED A 20.00, BEITRAG TEST, MITGLIED B 30.00|2/TEST, MITGLIED A ZUSATZBETRAG|3/TEST, MITGLIED B ZUSATZBETRAG'
      true,  true,  4, 3, 'Beitrag|Beitrag 50.00, Zusatzgruppe 20.00|Zusatzbetrag|Zusatzbetrag', '1/TEST, ZAHLER BEITRAG TEST, MITGLIED A 50.00, ZUSATZGRUPPE TEST, MITGLIED A 20.00, BEITRAG TEST, MITGLIED B 30.00|2/TEST, MITGLIED A ZUSATZBETRAG|3/TEST, MITGLIED B ZUSATZBETRAG'
      """)
  void prueftAlleKombinationenDerZusammenfassung(boolean sollZusammenfassen,
      boolean lastschriftZusammenfassen, int erwarteteSollbuchungen,
      int erwarteteLastschriften, String erwarteterSollbuchungsVerwendungszweck,
      String erwarteterLastschriftVerwendungszweck) throws Exception
  {
    Mitglied zahler = erstelleMitglied("Zahler", 0, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    Mitglied a = erstelleMitglied("Mitglied A", 50, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);
    Mitglied b = erstelleMitglied("Mitglied B", 30, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    a.setAbweichenderZahlerID(Long.parseLong(zahler.getID()));
    a.store();
    b.setAbweichenderZahlerID(Long.parseLong(zahler.getID()));
    b.store();

    Beitragsgruppe sekundaer = erstelleBeitragsgruppe("Zusatzgruppe", 20);

    SekundaereBeitragsgruppe zuordnung = (SekundaereBeitragsgruppe) Einstellungen
        .getDBService().createObject(SekundaereBeitragsgruppe.class, null);
    zuordnung.setMitglied(Integer.parseInt(a.getID()));
    zuordnung.setBeitragsgruppe(Integer.parseInt(sekundaer.getID()));
    zuordnung.store();

    erstelleZusatzbetrag(a, "10.00", STICHTAG, IntervallZusatzzahlung.KEIN,
        null);
    erstelleZusatzbetrag(b, "15.00", STICHTAG, IntervallZusatzzahlung.KEIN,
        null);

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, true, sollZusammenfassen);

    parameter.kompakteabbuchung = lastschriftZusammenfassen;

    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);

    assertEquals(erwarteteSollbuchungen, anzahl(Sollbuchung.class));
    assertEquals(erwarteteLastschriften, anzahl(Lastschrift.class));

    BigDecimal gesamt = BigDecimal.ZERO;
    DBIterator<Sollbuchung> sollbuchungen = Einstellungen.getDBService()
        .createList(Sollbuchung.class);

    while (sollbuchungen.hasNext())
    {
      gesamt = gesamt.add(sollbuchungen.next().getBetrag());
    }

    assertEquals(new BigDecimal("125.00"), gesamt);

    sollbuchungen.begin();
    List<String> tatsaechlicheZwecke = new ArrayList<>();

    while (sollbuchungen.hasNext())
    {
      Sollbuchung sb = sollbuchungen.next();
      tatsaechlicheZwecke.add(sb.getZweck1());
    }

    List<String> erwarteteZwecke = Arrays
        .asList(erwarteterSollbuchungsVerwendungszweck.split("\\|"));

    Collections.sort(tatsaechlicheZwecke);
    Collections.sort(erwarteteZwecke);

    assertEquals(erwarteteZwecke, tatsaechlicheZwecke);

    DBIterator<Lastschrift> lastschriften = Einstellungen.getDBService()
        .createList(Lastschrift.class);
    List<String> tatsaechlicheZweckeLastschrift = new ArrayList<>();

    while (lastschriften.hasNext())
    {
      Lastschrift ls = lastschriften.next();
      tatsaechlicheZweckeLastschrift.add(ls.getVerwendungszweck());
    }

    List<String> erwarteteZweckeLastschrift = Arrays
        .asList(erwarteterLastschriftVerwendungszweck.split("\\|"));

    Collections.sort(erwarteteZweckeLastschrift);
    Collections.sort(tatsaechlicheZweckeLastschrift);

    assertEquals(erwarteteZweckeLastschrift, tatsaechlicheZweckeLastschrift);
  }

  @Test
  void fasstBeitragSekundaereBeitragsgruppeUndZusatzbetragZusammen()
      throws Exception
  {
    Mitglied mitglied = erstelleMitglied("Zusammenfassung", 50, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    Beitragsgruppe sekundaer = erstelleBeitragsgruppe("Sekundaer", 20);

    SekundaereBeitragsgruppe zuordnung = (SekundaereBeitragsgruppe) Einstellungen
        .getDBService().createObject(SekundaereBeitragsgruppe.class, null);
    zuordnung.setMitglied(Integer.parseInt(mitglied.getID()));
    zuordnung.setBeitragsgruppe(Integer.parseInt(sekundaer.getID()));
    zuordnung.store();

    erstelleZusatzbetrag(mitglied, "15.00", STICHTAG,
        IntervallZusatzzahlung.KEIN, null);

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, true, true);
    parameter.kompakteabbuchung = true;

    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);

    assertEquals(1, anzahl(Sollbuchung.class));
    assertEquals(1, anzahl(Lastschrift.class));

    Sollbuchung sollbuchung = einzigeSollbuchung();

    assertEquals(new BigDecimal("85.00"), sollbuchung.getBetrag());
    assertEquals(3, positionen(sollbuchung).size());

    Lastschrift lastschrift = einzigeLastschrift();

    assertEquals(new BigDecimal("85.00"), lastschrift.getBetrag());
    assertEquals(mitglied.getID(),
        String.valueOf(lastschrift.getMitglied().getID()));

    assertEquals("Beitrag 50.00, Sekundaer 20.00, Zusatzbetrag 15.00",
        sollbuchung.getZweck1());

    assertEquals(
        "1/TEST, ZUSAMMENFASSUNG BEITRAG 50.00, SEKUNDAER 20.00, ZUSATZBETRAG 15.00",
        lastschrift.getVerwendungszweck());
  }

  @Test
  void fasstLastschriftenBeiGemeinsamemZahlerZusammen() throws Exception
  {
    Mitglied zahler = erstelleMitglied("Familienzahler", 0, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    Mitglied a = erstelleMitglied("Familienmitglied A", 40, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);
    Mitglied b = erstelleMitglied("Familienmitglied B", 60, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    a.setAbweichenderZahlerID(Long.parseLong(zahler.getID()));
    a.store();
    b.setAbweichenderZahlerID(Long.parseLong(zahler.getID()));
    b.store();

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, false, false);
    parameter.kompakteabbuchung = true;

    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);

    assertEquals(2, anzahl(Sollbuchung.class));
    assertEquals(1, anzahl(Lastschrift.class));

    Lastschrift lastschrift = einzigeLastschrift();

    assertEquals(new BigDecimal("100.00"), lastschrift.getBetrag());
    assertEquals(zahler.getID(),
        String.valueOf(lastschrift.getMitglied().getID()));
    assertEquals(zahler.getIban(), lastschrift.getIban());
    assertEquals(zahler.getMandatID(), lastschrift.getMandatID());
  }

  @Test
  void behandeltSelbstzahlerBeiZusatzbetragUnabhaengigVomBeitrag()
      throws Exception
  {
    Mitglied zahler = erstelleMitglied("Beitragszahler", 0, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    Mitglied mitglied = erstelleMitglied("Selbstzahler", 50, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    mitglied.setAbweichenderZahlerID(Long.parseLong(zahler.getID()));
    mitglied.store();

    Zusatzbetrag zusatzbetrag = erstelleZusatzbetrag(mitglied, "20.00",
        STICHTAG, IntervallZusatzzahlung.KEIN, null);

    zusatzbetrag.setMitgliedzahltSelbst(true);
    zusatzbetrag.store();

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, true, true);
    parameter.kompakteabbuchung = true;

    new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class), null,
        null);

    assertEquals(2, anzahl(Sollbuchung.class));
    assertEquals(2, anzahl(Lastschrift.class));

    DBIterator<Sollbuchung> iterator = Einstellungen.getDBService()
        .createList(Sollbuchung.class);

    while (iterator.hasNext())
    {
      Sollbuchung sb = iterator.next();

      if (sb.getBetrag().compareTo(new BigDecimal("50.00")) == 0)
      {
        assertEquals(zahler.getID(), String.valueOf(sb.getZahlerId()));
      }
      else
      {
        assertEquals(mitglied.getID(), String.valueOf(sb.getZahlerId()));
        assertEquals(new BigDecimal("20.00"), sb.getBetrag());
      }
    }
  }

  @Test
  void rolltAbgebrocheneAbrechnungVollstaendigZurueck() throws Exception
  {
    Mitglied mitglied = erstelleMitglied("Rollback", 50, null, null,
        Zahlungsrhythmus.JAEHRLICH, Zahlungsweg.BASISLASTSCHRIFT);

    // Wiederkehrenden Zusatzbetrag anlegen, dessen Fälligkeit
    // während der Abrechnung verändert wird.
    LocalDate ersteFaelligkeit = STICHTAG.minusMonths(1);

    Zusatzbetrag zusatzbetrag = erstelleZusatzbetrag(mitglied, "15.00",
        ersteFaelligkeit, IntervallZusatzzahlung.MONATLICH, null);

    Formular formular = erstelleRechnungsformular();

    AbrechnungSEPAParam parameter = parameter(Abrechnungsmodi.ALLE,
        alsDatum(STICHTAG), null, null, true, false);

    parameter.rechnung = true;
    parameter.rechnungsformular = formular;
    parameter.rechnungsdatum = alsDatum(STICHTAG);
    parameter.rechnungstext = "Rollback-Test";
    parameter.rechnungsdokumentSpeichern = true;

    List<Path> dateienVorher = dateienImBelegspeicher();

    // Abrechnung bis zur vollständigen Erstellung der
    // Datenbankobjekte durchführen und anschließend abbrechen.
    Throwable thrown = null;

    try
    {
      new AbrechnungSEPA().abrechnen(parameter, mock(ProgressMonitor.class),
          null, abrechnungslauf -> {
            try
            {
              // Kontrollieren, dass vor dem Abbruch tatsächlich
              // alle relevanten Objekte angelegt wurden.
              assertEquals(1, anzahl(Abrechnungslauf.class));
              assertEquals(2, anzahl(Sollbuchung.class));
              assertEquals(2, anzahl(Rechnung.class));

              assertEquals(3, anzahl(Buchung.class));

              assertEquals(2, anzahl(Lastschrift.class));

              assertTrue(anzahl(SollbuchungPosition.class) > 0);

              // Die erste Buchung muss das Rechnungsdokument
              // als Beleg enthalten.
              DBIterator<Buchung> buchungen = Einstellungen.getDBService()
                  .createList(Buchung.class);

              boolean belegVorhanden = false;

              while (buchungen.hasNext())
              {
                Buchung buchung = buchungen.next();

                if (!buchung.getBelegList().hasNext())
                {
                  belegVorhanden = true;
                }
              }

              assertTrue(belegVorhanden,
                  "Vor dem Abbruch muss ein Belegdokument existieren");

              assertEquals(2,
                  dateienImBelegspeicher().size() - dateienVorher.size());

              // Gezielter Abbruch nach vollständiger Erstellung.
              throw new ApplicationException("Test: Abbruch der Abrechnung");
            }
            catch (Exception e)
            {
              throw new ApplicationException("Fehler bei der Abrechnung");
            }
          });
    }

    catch (Throwable e)
    {
      thrown = e;
    }

    if (thrown instanceof AssertionFailedError)
    {
      throw (AssertionFailedError) thrown;
    }

    assertNotNull(thrown, "Es wurde keine Exception geworfen");
    assertInstanceOf(ApplicationException.class, thrown);

    // Sämtliche durch den Abrechnungslauf erzeugten Datenbankobjekte müssen
    // zurückgerollt worden sein.

    assertEquals(0, anzahl(Abrechnungslauf.class),
        "Abrechnungslauf wurde nicht zurückgerollt");

    assertEquals(0, anzahl(Sollbuchung.class),
        "Sollbuchungen wurden nicht zurückgerollt");

    assertEquals(0, anzahl(SollbuchungPosition.class),
        "Sollbuchungspositionen wurden nicht zurückgerollt");

    assertEquals(0, anzahl(Lastschrift.class),
        "Lastschriften wurden nicht zurückgerollt");

    assertEquals(0, anzahl(Buchung.class),
        "Istbuchungen bzw. Gegenbuchungen wurden nicht zurückgerollt");

    assertEquals(0, anzahl(Rechnung.class),
        "Rechnungen wurden nicht zurückgerollt");

    assertEquals(0, anzahl(Beleg.class),
        "Belegdokumente wurden nicht zurückgerollt");

    assertEquals(0, anzahl(ZusatzbetragAbrechnungslauf.class),
        "Zuordnungen der Zusatzbeträge zum Abrechnungslauf wurden nicht zurückgerollt");

    // Auch die Fälligkeit des wiederkehrenden Zusatzbetrags
    // muss auf den ursprünglichen Wert zurückgesetzt worden sein.
    Zusatzbetrag geladenerZusatzbetrag = ladeZusatzbetrag(zusatzbetrag);

    assertEquals(ersteFaelligkeit,
        lokalesDatum(geladenerZusatzbetrag.getFaelligkeit()),
        "Fälligkeit des Zusatzbetrags wurde nicht zurückgesetzt");

    assertEquals(dateienVorher, dateienImBelegspeicher(),
        "Nach dem Rollback sind verwaiste Buchungsbelege vorhanden");

    // TODO Einstellungen müssen explizit neu geladen werden, sollte noch anders
    // gelöst werden
    Einstellungen.loadEinstellungen();

    assertEquals(1,
        Einstellungen.getEinstellung(Property.BELEG_ZAEHLER_BUCHUNG));

    assertEquals(1, Einstellungen.getEinstellung(Property.RECHNUNG_ZAHLER));
  }

  private List<Path> dateienImBelegspeicher() throws Exception
  {
    Path root = Path.of(Einstellungen.getBelegBuchungVerzeichnis());

    if (!Files.exists(root))
    {
      return List.of();
    }

    try (var dateien = Files.walk(root))
    {
      return dateien.filter(Files::isRegularFile).sorted().toList();
    }
  }

  private Lastschrift einzigeLastschrift() throws Exception
  {
    DBIterator<Lastschrift> iterator = Einstellungen.getDBService()
        .createList(Lastschrift.class);

    assertEquals(1, iterator.size());
    return iterator.next();
  }

  private AbrechnungSEPAParam parameter(int abrechnungsmodus, Date stichtag,
      Date von, Date bis, boolean zusatzbetraege,
      boolean sollbuchungenZusammenfassen)
  {
    return new AbrechnungSEPAParam(abrechnungsmodus, "Beitrag",
        Monat.DEZEMBER.getKey(), stichtag, von, null, bis,
        Boolean.valueOf(zusatzbetraege), alsDatum(STICHTAG),
        sollbuchungenZusammenfassen);
  }

  private Mitglied erstelleMitglied(String name, int betrag, LocalDate eintritt,
      LocalDate austritt, int zahlungsrhythmus, int zahlungsweg)
      throws Exception
  {
    Mitglied mitglied = (Mitglied) Einstellungen.getDBService()
        .createObject(Mitglied.class, null);
    mitglied.setMitgliedstyp(Long.valueOf(Mitgliedstyp.MITGLIED));
    mitglied.setPersonenart("N");
    mitglied.setName("Test");
    mitglied.setVorname(name);
    mitglied.setGeschlecht("o");
    mitglied.setGeburtsdatum(alsDatum(LocalDate.of(1990, 1, 1)));
    mitglied.setStrasse("Teststraße 1");
    mitglied.setPlz("12345");
    mitglied.setOrt("Testort");
    mitglied.setStaat("DE");
    mitglied.setAdressierungszusatz("");
    mitglied.setEintritt(
        alsDatum(eintritt == null ? LocalDate.of(2020, 1, 1) : eintritt));
    if (austritt != null)
    {
      mitglied.setAustritt(alsDatum(austritt));
    }
    mitglied
        .setBeitragsgruppe(erstelleBeitragsgruppe("Gruppe " + name, betrag));
    mitglied.setZahlungsrhythmus(Integer.valueOf(zahlungsrhythmus));
    mitglied.setZahlungsweg(Integer.valueOf(zahlungsweg));
    if (zahlungsweg == Zahlungsweg.BASISLASTSCHRIFT)
    {
      mitglied.setIban("DE89370400440532013000");
      mitglied.setBic("COBADEFFXXX");
      mitglied.setMandatID("MANDAT-" + name);
      mitglied.setMandatDatum(alsDatum(LocalDate.of(2020, 1, 1)));
    }
    mitglied.store();
    return mitglied;
  }

  private Beitragsgruppe erstelleBeitragsgruppe(String bezeichnung, int betrag)
      throws Exception
  {
    Beitragsgruppe gruppe = (Beitragsgruppe) Einstellungen.getDBService()
        .createObject(Beitragsgruppe.class, null);
    gruppe.setBezeichnung(bezeichnung);
    gruppe.setBeitragsArt(ArtBeitragsart.NORMAL.getKey());
    gruppe.setHasAltersstaffel(false);
    gruppe.setBetrag(BigDecimal.valueOf(betrag));
    gruppe.setBetragMonatlich(BigDecimal.valueOf(betrag));
    gruppe.setBetragVierteljaehrlich(BigDecimal.valueOf(betrag));
    gruppe.setBetragHalbjaehrlich(BigDecimal.valueOf(betrag));
    gruppe.setBetragJaehrlich(BigDecimal.valueOf(betrag));
    gruppe.store();
    return gruppe;
  }

  private Buchungsart erstelleBuchungsart(String bezeichnung, int art)
      throws Exception
  {
    Buchungsart buchungsart = (Buchungsart) Einstellungen.getDBService()
        .createObject(Buchungsart.class, null);
    buchungsart.setNummer(bezeichnung);
    buchungsart.setBezeichnung(bezeichnung);
    buchungsart.setArt(art);
    buchungsart.setRegexp(false);
    buchungsart.setSpende(false);
    buchungsart.setAbschreibung(false);
    buchungsart.store();
    return buchungsart;
  }

  private Buchungsklasse erstelleBuchungsklasse(String bezeichnung)
      throws Exception
  {
    Buchungsklasse klasse = (Buchungsklasse) Einstellungen.getDBService()
        .createObject(Buchungsklasse.class, null);
    klasse.setNummer(bezeichnung);
    klasse.setBezeichnung(bezeichnung);
    klasse.store();
    return klasse;
  }

  private Zusatzbetrag erstelleZusatzbetrag(Mitglied mitglied, String betrag,
      LocalDate faelligkeit, int intervall, LocalDate endedatum)
      throws Exception
  {
    Zusatzbetrag zusatzbetrag = (Zusatzbetrag) Einstellungen.getDBService()
        .createObject(Zusatzbetrag.class, null);
    zusatzbetrag.setMitglied(Integer.valueOf(mitglied.getID()));
    zusatzbetrag.setStartdatum(alsDatum(faelligkeit));
    zusatzbetrag.setFaelligkeit(alsDatum(faelligkeit));
    zusatzbetrag.setIntervall(Integer.valueOf(intervall));
    zusatzbetrag.setEndedatum(endedatum == null ? null : alsDatum(endedatum));
    zusatzbetrag.setBuchungstext("Zusatzbetrag");
    zusatzbetrag.setBetrag(new BigDecimal(betrag));
    zusatzbetrag.setMitgliedzahltSelbst(true);
    zusatzbetrag.setZahlungsweg(new Zahlungsweg(Zahlungsweg.STANDARD));
    zusatzbetrag.store();
    return zusatzbetrag;
  }

  private Zusatzbetrag ladeZusatzbetrag(Zusatzbetrag zusatzbetrag)
      throws Exception
  {
    return (Zusatzbetrag) Einstellungen.getDBService()
        .createObject(Zusatzbetrag.class, zusatzbetrag.getID());
  }

  private Formular erstelleRechnungsformular() throws Exception
  {
    ByteArrayOutputStream pdf = new ByteArrayOutputStream();
    Document dokument = new Document();
    PdfWriter.getInstance(dokument, pdf);
    dokument.open();
    dokument.add(new Paragraph("Rechnungsvorlage"));
    dokument.close();

    Formular formular = (Formular) Einstellungen.getDBService()
        .createObject(Formular.class, null);
    formular.setBezeichnung("Testrechnung");
    formular.setArt(FormularArt.RECHNUNG);
    formular.setInhalt(pdf.toByteArray());
    formular.store();
    return formular;
  }

  private Sollbuchung einzigeSollbuchung() throws Exception
  {
    DBIterator<Sollbuchung> iterator = Einstellungen.getDBService()
        .createList(Sollbuchung.class);
    assertEquals(1, iterator.size());
    return iterator.next();
  }

  private List<SollbuchungPosition> positionen(Sollbuchung sollbuchung)
      throws Exception
  {
    DBIterator<SollbuchungPosition> iterator = Einstellungen.getDBService()
        .createList(SollbuchungPosition.class);
    iterator.addFilter("sollbuchung = ?", sollbuchung.getID());
    List<SollbuchungPosition> result = new ArrayList<>();
    while (iterator.hasNext())
    {
      result.add(iterator.next());
    }
    return result;
  }

  private int anzahl(Class<? extends DBObject> type) throws Exception
  {
    return Einstellungen.getDBService().createList(type).size();
  }

  private List<Mitglied> mitglieder(DBIterator<Mitglied> iterator)
      throws Exception
  {
    List<Mitglied> result = new ArrayList<>();
    while (iterator.hasNext())
    {
      result.add(iterator.next());
    }
    return result;
  }

  private static Date alsDatum(LocalDate datum)
  {
    return Date.from(datum.atStartOfDay(ZoneId.systemDefault()).toInstant());
  }

  private static LocalDate lokalesDatum(Date datum)
  {
    if (datum instanceof java.sql.Date sqlDate)
    {
      return sqlDate.toLocalDate();
    }
    return datum.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
  }
}
