
package de.jost_net.JVerein.server;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.Date;

import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.SplitbuchungTyp;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Konto;
import de.willuhn.util.ApplicationException;

/**
 * Integrationstests für SplitBuchung mit echter H2-Datenbank.
 */
class SplitBuchungTest extends AbstractH2Test
{
  /**
   * Erstellt eine echte Buchung in der H2-Datenbank.
   */
  private Buchung createBuchung(String betrag)
      throws RemoteException, ApplicationException
  {
    Konto konto = (Konto) Einstellungen.getDBService().createObject(Konto.class,
        null);
    konto.setNummer("100");
    konto.setBezeichnung("Testkonto");
    konto.setEroeffnung(new Date());
    konto.store();

    Buchungsart buchungsart = (Buchungsart) Einstellungen.getDBService()
        .createObject(Buchungsart.class, null);
    buchungsart.setNummer("100");
    buchungsart.setBezeichnung("Buchungsart");
    buchungsart.store();

    Buchung buchung = (Buchung) Einstellungen.getDBService()
        .createObject(Buchung.class, null);
    buchung.setKonto(konto);
    buchung.setDatum(new Date());
    buchung.setBuchungsartId(Long.valueOf(buchungsart.getID()));

    buchung.setBetrag(new BigDecimal(betrag));

    return buchung;
  }

  /**
   * Prüft, ob beim Erstellen einer Splitbuchung automatisch eine Gegenbuchung
   * angelegt wird.
   */
  @Test
  void testCreateSplitbuchung() throws Exception
  {
    Buchung haupt = createBuchung("100.00");
    haupt.store();

    SplitBuchung split = new SplitBuchung(haupt);
    assertEquals(2, split.getBuchungen().size());

    assertEquals(split.getSumme(SplitbuchungTyp.HAUPT),
        new BigDecimal("100.00"));

    assertEquals(split.getSumme(SplitbuchungTyp.GEGEN),
        new BigDecimal("-100.00"));

    assertEquals(SplitbuchungTyp.HAUPT, haupt.getSplitTyp());

    assertEquals(haupt.getID(), haupt.getSplitId().toString());
  }

  /**
   * Prüft das Anlegen einer zusätzlichen Splitbuchung.
   */
  @Test
  void testCreateAdditionalSplitbuchung() throws Exception
  {
    Buchung haupt = createBuchung("100.00");
    haupt.store();

    SplitBuchung split = new SplitBuchung(haupt);

    Buchung teil = split.createSplitBuchung();
    teil.setBetrag(new BigDecimal("100.00"));
    teil.setSplitTyp(SplitbuchungTyp.SPLIT);

    split.addBuchung(teil);

    assertEquals(3, split.getBuchungen().size());
  }

  /**
   * Prüft, dass eine nicht ausgeglichene Splitbuchung nicht gespeichert werden
   * kann.
   */
  @Test
  void testPrepareStoreWithInvalidSum() throws Exception
  {
    Buchung haupt = createBuchung("100.00");
    haupt.store();

    SplitBuchung split = new SplitBuchung(haupt);

    Buchung teil = split.createSplitBuchung();
    teil.setBetrag(new BigDecimal("50.00"));
    teil.setSplitTyp(SplitbuchungTyp.SPLIT);

    split.addBuchung(teil);

    ApplicationException exception = assertThrows(ApplicationException.class,
        split::prepareStore);

    assertTrue(exception.getMessage().contains("Differenz"));
  }

  /**
   * Prüft das erfolgreiche Speichern einer vollständigen Splitbuchung.
   */
  @Test
  void testStoreSplitbuchung() throws Exception
  {
    Buchung haupt = createBuchung("100.00");
    haupt.store();

    SplitBuchung split = new SplitBuchung(haupt);

    Buchung teil1 = split.createSplitBuchung();
    teil1.setBetrag(new BigDecimal("60.00"));
    teil1.setSplitTyp(SplitbuchungTyp.SPLIT);
    split.addBuchung(teil1);

    Buchung teil2 = split.createSplitBuchung();
    teil2.setBetrag(new BigDecimal("40.00"));
    teil2.setSplitTyp(SplitbuchungTyp.SPLIT);
    split.addBuchung(teil2);

    assertDoesNotThrow(split::store);

    assertEquals(0, split.getSumme(SplitbuchungTyp.SPLIT)
        .compareTo(new BigDecimal("100.00")));
  }

  /**
   * Prüft, ob eine gespeicherte Splitbuchung wieder geladen werden kann.
   */
  @Test
  void testReloadSplitbuchung() throws Exception
  {
    Buchung haupt = createBuchung("100.00");
    haupt.store();

    SplitBuchung split = new SplitBuchung(haupt);

    Buchung teil = split.createSplitBuchung();
    teil.setBetrag(new BigDecimal("100.00"));
    teil.setSplitTyp(SplitbuchungTyp.SPLIT);
    split.addBuchung(teil);

    split.store();

    Buchung geladen = (Buchung) Einstellungen.getDBService()
        .createObject(Buchung.class, haupt.getID());

    assertNotNull(geladen.getSplitId());
    assertEquals(haupt.getID(), geladen.getSplitId().toString());

    SplitBuchung neuGeladen = new SplitBuchung(geladen);

    assertEquals(3, neuGeladen.getBuchungen().size());
    assertEquals(0, neuGeladen.getSumme(SplitbuchungTyp.SPLIT)
        .compareTo(new BigDecimal("100.00")));
  }

  /**
   * Prüft das Auflösen einer Splitbuchung.
   */
  @Test
  void testAufloesen() throws Exception
  {
    Buchung haupt = createBuchung("100.00");
    haupt.store();

    SplitBuchung split = new SplitBuchung(haupt);

    Buchung teil = split.createSplitBuchung();
    teil.setBetrag(new BigDecimal("100.00"));
    teil.setSplitTyp(SplitbuchungTyp.SPLIT);
    split.addBuchung(teil);

    split.store();

    Buchung geladen = (Buchung) Einstellungen.getDBService()
        .createObject(Buchung.class, haupt.getID());

    SplitBuchung gespeicherteSplitbuchung = new SplitBuchung(geladen);

    gespeicherteSplitbuchung.aufloesen(false);

    assertTrue(gespeicherteSplitbuchung.getBuchungen().isEmpty());

    Buchung wiederGeladen = (Buchung) Einstellungen.getDBService()
        .createObject(Buchung.class, haupt.getID());

    assertNull(wiederGeladen.getSplitId());
    assertNull(wiederGeladen.getSplitTyp());
  }

  /**
   * Prüft die Behandlung einer leeren Buchungsliste.
   */
  @Test
  void testEmptyBuchungen()
  {
    ApplicationException exception = assertThrows(ApplicationException.class,
        () -> new SplitBuchung((Buchung[]) null));

    assertEquals("Es wurden keine Buchungen übergeben()".replace("()", "."),
        exception.getMessage());
  }
}
