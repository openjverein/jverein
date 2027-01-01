package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.ArtBuchungsart;
import de.jost_net.JVerein.keys.SplitbuchungTyp;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Mitgliedstyp;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.jost_net.JVerein.server.AbstractH2Test;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.util.ApplicationException;

class SplitbuchungUtilTest extends AbstractH2Test
{
  private Konto konto;

  private record SplitPosition(Long buchungsartId, BigDecimal betrag)
  {
  }

  @BeforeEach
  void vorbereiten() throws Exception
  {
    Einstellungen.setEinstellung(Property.STEUERINBUCHUNG, false);
    Einstellungen.setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);
    Einstellungen.setEinstellung(Property.SPLITPOSITIONZWECK, false);
  }

  @Test
  void ordnetEinzelpositionOhneSplitZu() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, art, "100.00");

    Buchung buchung = erstelleBuchung("100.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    assertNull(buchung.getSplitId());
    assertEquals(Long.valueOf(art.getID()), buchung.getBuchungsartId());
    assertEquals(Long.valueOf(sollbuchung.getID()), buchung.getSollbuchungID());
  }

  @Test
  void fasstMehrerePositionenGleicherBuchungsartZusammen() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, art, "40.00");
    erstellePosition(sollbuchung, art, "60.00");
    erstellePosition(sollbuchung, art, "0.00");
    Buchung buchung = erstelleBuchung("100.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    assertNull(buchung.getSplitId());
    assertEquals(Long.valueOf(art.getID()), buchung.getBuchungsartId());
    assertEquals(Long.valueOf(sollbuchung.getID()), buchung.getSollbuchungID());
  }

  @Test
  void splittetVerschiedeneBuchungsarten() throws Exception
  {
    Buchungsart ersteArt = erstelleBuchungsart("Erste Art");
    Buchungsart zweiteArt = erstelleBuchungsart("Zweite Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, ersteArt, "40.00");
    erstellePosition(sollbuchung, zweiteArt, "60.00");
    Buchung buchung = erstelleBuchung("100.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    List<Buchung> splitbuchungen = ermittleSplitbuchungen(buchung);
    assertEquals(4, splitbuchungen.size());
    pruefeSplitPositionen(splitbuchungen,
        new SplitPosition(Long.valueOf(ersteArt.getID()),
            new BigDecimal("40.00")),
        new SplitPosition(Long.valueOf(zweiteArt.getID()),
            new BigDecimal("60.00")));
    assertEquals(new BigDecimal("100.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.HAUPT));
    assertEquals(new BigDecimal("-100.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.GEGEN));
  }

  @Test
  void behandeltPositiveUnterzahlungMehrererPositionen() throws Exception
  {
    Buchungsart ersteArt = erstelleBuchungsart("Erste Art");
    Buchungsart zweiteArt = erstelleBuchungsart("Zweite Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, ersteArt, "40.00");
    erstellePosition(sollbuchung, zweiteArt, "60.00");
    Buchung buchung = erstelleBuchung("80.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    List<Buchung> splitbuchungen = ermittleSplitbuchungen(buchung);
    assertEquals(4, splitbuchungen.size());
    assertEquals(new BigDecimal("80.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.HAUPT));
    assertEquals(new BigDecimal("-80.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.GEGEN));
    pruefeSplitPositionen(splitbuchungen,
        new SplitPosition(Long.valueOf(ersteArt.getID()),
            new BigDecimal("40.00")),
        new SplitPosition(Long.valueOf(zweiteArt.getID()),
            new BigDecimal("40.00")));
  }

  @Test
  void gibtPositiveUeberzahlungAlsRestbuchungZurueck() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, art, "100.00");
    Buchung buchung = erstelleBuchung("120.00", null, null);

    Buchung rest = SplitbuchungUtil.autoSplit(buchung, sollbuchung, false);

    assertNotNull(rest);
    assertEquals(new BigDecimal("20.00"), rest.getBetrag());
    assertNull(rest.getSollbuchungID());
    List<Buchung> splitbuchungen = ermittleSplitbuchungen(buchung);
    assertEquals(4, splitbuchungen.size());
    assertEquals(new BigDecimal("120.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.HAUPT));
    pruefeSplitPositionen(splitbuchungen,
        new SplitPosition(Long.valueOf(art.getID()), new BigDecimal("100.00")),
        new SplitPosition(Long.valueOf(art.getID()), new BigDecimal("20.00")));
  }

  @Test
  void behandeltNegativeUnterzahlungMehrererPositionen() throws Exception
  {
    Buchungsart ersteArt = erstelleBuchungsart("Erste Art");
    Buchungsart zweiteArt = erstelleBuchungsart("Zweite Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("-100.00");
    erstellePosition(sollbuchung, ersteArt, "-40.00");
    erstellePosition(sollbuchung, zweiteArt, "-60.00");
    Buchung buchung = erstelleBuchung("-80.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    List<Buchung> splitbuchungen = ermittleSplitbuchungen(buchung);
    assertEquals(4, splitbuchungen.size());
    assertEquals(new BigDecimal("-80.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.HAUPT));
    assertEquals(new BigDecimal("80.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.GEGEN));
    pruefeSplitPositionen(splitbuchungen,
        new SplitPosition(Long.valueOf(ersteArt.getID()),
            new BigDecimal("-40.00")),
        new SplitPosition(Long.valueOf(zweiteArt.getID()),
            new BigDecimal("-40.00")));
  }

  @Test
  void gibtNegativeUeberzahlungAlsRestbuchungZurueck() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("-100.00");
    erstellePosition(sollbuchung, art, "-100.00");
    Buchung buchung = erstelleBuchung("-120.00", null, null);

    Buchung rest = SplitbuchungUtil.autoSplit(buchung, sollbuchung, false);

    assertNotNull(rest);
    assertEquals(new BigDecimal("-20.00"), rest.getBetrag());
    assertNull(rest.getSollbuchungID());
    List<Buchung> splitbuchungen = ermittleSplitbuchungen(buchung);
    assertEquals(4, splitbuchungen.size());
    assertEquals(new BigDecimal("-120.00"),
        betragFuerSplitTyp(splitbuchungen, SplitbuchungTyp.HAUPT));
    pruefeSplitPositionen(splitbuchungen,
        new SplitPosition(Long.valueOf(art.getID()), new BigDecimal("-100.00")),
        new SplitPosition(Long.valueOf(art.getID()), new BigDecimal("-20.00")));
  }

  @Test
  void ziehtBereitsZugeordneteBuchungenAb() throws Exception
  {
    Buchungsart ersteArt = erstelleBuchungsart("Erste Art");
    Buchungsart zweiteArt = erstelleBuchungsart("Zweite Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, ersteArt, "50.00");
    erstellePosition(sollbuchung, zweiteArt, "50.00");
    erstelleBuchung("20.00", sollbuchung, ersteArt);
    Buchung buchung = erstelleBuchung("80.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    pruefeSplitPositionen(ermittleSplitbuchungen(buchung),
        new SplitPosition(Long.valueOf(ersteArt.getID()),
            new BigDecimal("30.00")),
        new SplitPosition(Long.valueOf(zweiteArt.getID()),
            new BigDecimal("50.00")));
  }

  @Test
  void ignoriertBereitsUeberzahltePosition() throws Exception
  {
    Buchungsart ersteArt = erstelleBuchungsart("Erste Art");
    Buchungsart zweiteArt = erstelleBuchungsart("Zweite Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, ersteArt, "40.00");
    erstellePosition(sollbuchung, zweiteArt, "60.00");
    erstelleBuchung("50.00", sollbuchung, ersteArt);
    Buchung buchung = erstelleBuchung("60.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    assertNull(buchung.getSplitId());
    assertEquals(Long.valueOf(zweiteArt.getID()), buchung.getBuchungsartId());
    assertEquals(Long.valueOf(sollbuchung.getID()), buchung.getSollbuchungID());
  }

  @Test
  void wirftOhneFallbackBeiPositionOhneBuchungsart() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, art, "50.00");
    erstellePosition(sollbuchung, null, "50.00");
    Buchung buchung = erstelleBuchung("100.00", null, null);

    assertThrows(ApplicationException.class,
        () -> SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));
    assertNull(buchung.getSplitId());
    assertNull(buchung.getSollbuchungID());
  }

  @Test
  void verwendetFallbackBeiPositionOhneBuchungsart() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, art, "100.00");
    erstellePosition(sollbuchung, null, "0.00");
    Buchung buchung = erstelleBuchung("100.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, true));

    assertNull(buchung.getSplitId());
    assertEquals(Long.valueOf(art.getID()), buchung.getBuchungsartId());
    assertEquals(Long.valueOf(sollbuchung.getID()), buchung.getSollbuchungID());
  }

  @Test
  void lehntLeerePositionslisteMitUndOhneFallbackAb() throws Exception
  {
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    Buchung buchung = erstelleBuchung("100.00", null, null);

    assertThrows(ApplicationException.class,
        () -> SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));
    assertThrows(ApplicationException.class,
        () -> SplitbuchungUtil.autoSplit(buchung, sollbuchung, true));
    assertNull(buchung.getSollbuchungID());
  }

  @Test
  void entferntSollbuchungszuordnungOhneSollbuchung() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, art, "100.00");
    Buchung buchung = erstelleBuchung("100.00", sollbuchung, art);

    assertNull(SplitbuchungUtil.autoSplit(buchung, null, false));

    assertNull(buchung.getSollbuchungID());
  }

  @Test
  void behaeltUnterzahlungBeiEinzelpositionOhneSplit() throws Exception
  {
    Buchungsart art = erstelleBuchungsart("Eine Art");
    Sollbuchung sollbuchung = erstelleSollbuchung("100.00");
    erstellePosition(sollbuchung, art, "100.00");
    Buchung buchung = erstelleBuchung("80.00", null, null);

    assertNull(SplitbuchungUtil.autoSplit(buchung, sollbuchung, false));

    assertNull(buchung.getSplitId());
    assertEquals(Long.valueOf(art.getID()), buchung.getBuchungsartId());
    assertEquals(Long.valueOf(sollbuchung.getID()), buchung.getSollbuchungID());
  }

  private Sollbuchung erstelleSollbuchung(String betrag) throws Exception
  {
    Mitglied mitglied = (Mitglied) Einstellungen.getDBService()
        .createObject(Mitglied.class, null);
    mitglied.setMitgliedstyp(Long.valueOf(Mitgliedstyp.SPENDER));
    mitglied.setPersonenart("N");
    mitglied.setName("Test");
    mitglied.setVorname("Mitglied");
    mitglied.setGeschlecht("o");
    mitglied.setGeburtsdatum(new Date());
    mitglied.setStrasse("");
    mitglied.setPlz("");
    mitglied.setOrt("");
    mitglied.setStaat("DE");
    mitglied.setAdressierungszusatz("");
    mitglied.setEintritt(new Date());
    mitglied.setZahlungsweg(Zahlungsweg.ÜBERWEISUNG);
    mitglied.store();

    Sollbuchung sollbuchung = (Sollbuchung) Einstellungen.getDBService()
        .createObject(Sollbuchung.class, null);
    sollbuchung.setMitglied(mitglied);
    sollbuchung.setZahler(mitglied);
    sollbuchung.setDatum(new Date());
    sollbuchung.setZweck1("Testsollbuchung");
    sollbuchung.setBetrag(new BigDecimal(betrag));
    sollbuchung.store();
    return sollbuchung;
  }

  private void erstellePosition(Sollbuchung sollbuchung,
      Buchungsart buchungsart, String betrag) throws Exception
  {
    SollbuchungPosition position = (SollbuchungPosition) Einstellungen
        .getDBService().createObject(SollbuchungPosition.class, null);
    position.setSollbuchung(sollbuchung.getID());
    position.setDatum(new Date());
    position.setBetrag(new BigDecimal(betrag));
    position.setZweck("Testposition");
    if (buchungsart != null)
    {
      position.setBuchungsartId(Long.valueOf(buchungsart.getID()));
    }
    position.store();
  }

  private Buchung erstelleBuchung(String betrag, Sollbuchung sollbuchung,
      Buchungsart buchungsart) throws Exception
  {
    if (konto == null)
    {
      konto = (Konto) Einstellungen.getDBService().createObject(Konto.class,
          null);
      konto.setNummer("100");
      konto.setBezeichnung("Testkonto");
      konto.setEroeffnung(new Date());
      konto.store();
    }

    Buchung buchung = (Buchung) Einstellungen.getDBService()
        .createObject(Buchung.class, null);
    buchung.setKonto(konto);
    buchung.setDatum(new Date());
    buchung.setBetrag(new BigDecimal(betrag));
    if (sollbuchung != null)
    {
      buchung.setSollbuchung(sollbuchung);
    }
    if (buchungsart != null)
    {
      buchung.setBuchungsartId(Long.valueOf(buchungsart.getID()));
    }
    buchung.store();
    return buchung;
  }

  private List<Buchung> ermittleSplitbuchungen(Buchung buchung) throws Exception
  {
    DBIterator<Buchung> iterator = Einstellungen.getDBService()
        .createList(Buchung.class);
    iterator.addFilter("splitid = ?", buchung.getID());
    List<Buchung> splitbuchungen = new ArrayList<>();
    while (iterator.hasNext())
    {
      splitbuchungen.add(iterator.next());
    }
    return splitbuchungen;
  }

  private void pruefeSplitPositionen(List<Buchung> buchungen,
      SplitPosition... erwartetePositionen) throws Exception
  {
    List<SplitPosition> tatsaechlichePositionen = new ArrayList<>();
    for (Buchung buchung : buchungen)
    {
      if (buchung.getSplitTyp() == SplitbuchungTyp.SPLIT)
      {
        tatsaechlichePositionen.add(
            new SplitPosition(buchung.getBuchungsartId(), buchung.getBetrag()));
      }
    }
    List<SplitPosition> erwarteteListe = new ArrayList<>(
        List.of(erwartetePositionen));
    Comparator<SplitPosition> sortierung = Comparator
        .comparing(SplitPosition::buchungsartId)
        .thenComparing(SplitPosition::betrag);
    tatsaechlichePositionen.sort(sortierung);
    erwarteteListe.sort(sortierung);
    assertEquals(erwarteteListe, tatsaechlichePositionen);
  }

  private BigDecimal betragFuerSplitTyp(List<Buchung> buchungen, int typ)
      throws Exception
  {
    BigDecimal betrag = null;
    int treffer = 0;
    for (Buchung buchung : buchungen)
    {
      if (buchung.getSplitTyp() == typ)
      {
        betrag = buchung.getBetrag();
        treffer++;
      }
    }
    assertEquals(1, treffer);
    return betrag;
  }

  private Buchungsart erstelleBuchungsart(String bezeichnung) throws Exception
  {
    Buchungsart buchungsart = (Buchungsart) Einstellungen.getDBService()
        .createObject(Buchungsart.class, null);
    buchungsart.setNummer(bezeichnung);
    buchungsart.setBezeichnung(bezeichnung);
    buchungsart.setArt(ArtBuchungsart.EINNAHME);
    buchungsart.setRegexp(false);
    buchungsart.setSpende(false);
    buchungsart.setAbschreibung(false);
    buchungsart.store();
    return buchungsart;
  }

}
