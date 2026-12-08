
package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.HashMap;

import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.jost_net.JVerein.server.AbstractH2Test;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.util.ApplicationException;

class SplitbuchungUtilTest extends AbstractH2Test
{
  @SuppressWarnings("unchecked")
  private <T> T createObject(Class<T> clazz) throws RemoteException
  {
    return Einstellungen.getDBService()
        .createObject((Class<? extends DBObject>) clazz, null);
  }

  private Buchungsart createBuchungsart(String nummer) throws Exception
  {
    Buchungsart ba = createObject(Buchungsart.class);
    ba.setNummer(nummer);
    ba.setBezeichnung("Test " + nummer);
    ba.setArt(0);
    ba.setStatus(0);
    ba.setSpende(false);
    ba.setAbschreibung(false);
    ba.setRegexp(false);
    ba.store();

    return ba;
  }

  private Sollbuchung createSollbuchung(String betrag) throws Exception
  {
    Sollbuchung soll = createObject(Sollbuchung.class);
    soll.setBetrag(new BigDecimal(betrag));
    soll.store();

    return soll;
  }

  private SollbuchungPosition createPosition(Sollbuchung soll,
      Buchungsart buchungsart, String betrag, String zweck) throws Exception
  {
    SollbuchungPosition position = createObject(SollbuchungPosition.class);

    position.setSollbuchung(soll.getID());
    position.setBuchungsartId(Long.valueOf(buchungsart.getID()));
    position.setBetrag(new BigDecimal(betrag));
    position.setZweck(zweck);
    position.store();

    return position;
  }

  private Buchung createBuchung(String betrag) throws Exception
  {
    Buchung buchung = createObject(Buchung.class);
    buchung.setBetrag(new BigDecimal(betrag));
    buchung.store();

    return buchung;
  }

  private void setEinstellung(Property property, Object value)
      throws RemoteException, ApplicationException
  {
    Einstellungen.setEinstellung(property, value);
  }

  // ------------------------------------------------------------
  // positionenZusammenfassen
  // ------------------------------------------------------------

  @Test
  void testPositionenZusammenfassen() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);

    Buchungsart ba = createBuchungsart("100");

    Sollbuchung soll = createSollbuchung("100.00");

    createPosition(soll, ba, "30.00", "Mitgliedsbeitrag");
    createPosition(soll, ba, "70.00", "Zusatzbeitrag");

    HashMap<String, BigDecimal> splitMap = new HashMap<>();
    HashMap<String, String> zweckMap = new HashMap<>();

    SplitbuchungUtil.positionenZusammenfassen(soll, splitMap, zweckMap);

    String key = ba.getID() + "-#";

    assertEquals(0, splitMap.get(key).compareTo(new BigDecimal("100.00")));

    assertEquals("Mitgliedsbeitrag, Zusatzbeitrag", zweckMap.get(key));
  }

  @Test
  void testPositionenOhneBuchungsart() throws Exception
  {
    Sollbuchung soll = createSollbuchung("100.00");

    SollbuchungPosition position = createObject(SollbuchungPosition.class);

    position.setSollbuchung(soll.getID());
    position.setBetrag(new BigDecimal("100.00"));
    position.store();

    assertThrows(ApplicationException.class, () -> SplitbuchungUtil
        .positionenZusammenfassen(soll, new HashMap<>(), new HashMap<>()));
  }

  // ------------------------------------------------------------
  // positionenAbgleichen
  // ------------------------------------------------------------

  @Test
  void testPositionenAbgleichen() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);

    Buchungsart ba = createBuchungsart("100");

    Sollbuchung soll = createSollbuchung("100.00");

    createPosition(soll, ba, "100.00", "Beitrag");

    HashMap<String, BigDecimal> splitMap = new HashMap<>();
    HashMap<String, String> zweckMap = new HashMap<>();

    SplitbuchungUtil.positionenAbgleichen(soll, splitMap, zweckMap, true);

    assertEquals(0,
        splitMap.get(ba.getID() + "-#").compareTo(new BigDecimal("100.00")));
  }

  // ------------------------------------------------------------
  // autoSplit
  // ------------------------------------------------------------

  @Test
  void testAutoSplitNullSollbuchung() throws Exception
  {
    Buchung buchung = createBuchung("100.00");

    Buchung rest = SplitbuchungUtil.autoSplit(buchung, null, false);

    assertNull(rest);

    assertNull(buchung.getSollbuchung());
  }

  @Test
  void testAutoSplitEmptyPositions() throws Exception
  {
    Buchung buchung = createBuchung("100.00");
    Sollbuchung soll = createSollbuchung("100.00");

    ApplicationException exception = assertThrows(ApplicationException.class,
        () -> SplitbuchungUtil.autoSplit(buchung, soll, false));

    assertEquals("Sollbuchung enthält keine Positionen",
        exception.getMessage());
  }

  @Test
  void testAutoSplitSinglePosition() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);

    Buchungsart ba = createBuchungsart("100");

    Sollbuchung soll = createSollbuchung("100.00");
    createPosition(soll, ba, "100.00", "Beitrag");

    Buchung buchung = createBuchung("100.00");

    Buchung rest = SplitbuchungUtil.autoSplit(buchung, soll, false);

    assertNull(rest);

    assertEquals(ba.getID(), buchung.getBuchungsartId());

    assertNotNull(buchung.getSollbuchung());
  }

  @Test
  void testAutoSplitTwoPositions() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);
    setEinstellung(Property.SPLITPOSITIONZWECK, true);

    Buchungsart ba1 = createBuchungsart("100");
    Buchungsart ba2 = createBuchungsart("200");

    Sollbuchung soll = createSollbuchung("100.00");

    createPosition(soll, ba1, "60.00", "Beitrag");
    createPosition(soll, ba2, "40.00", "Spende");

    Buchung buchung = createBuchung("100.00");

    Buchung rest = SplitbuchungUtil.autoSplit(buchung, soll, false);

    assertNull(rest);

    assertNotNull(buchung.getSplitId());

    SplitbuchungUtil.positionenAbgleichen(soll, new HashMap<>(),
        new HashMap<>(), true);
  }

  @Test
  void testAutoSplitWithRestbetrag() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);
    setEinstellung(Property.SPLITPOSITIONZWECK, true);

    Buchungsart ba1 = createBuchungsart("100");
    Buchungsart ba2 = createBuchungsart("200");

    Sollbuchung soll = createSollbuchung("100.00");

    createPosition(soll, ba1, "60.00", "Beitrag");
    createPosition(soll, ba2, "40.00", "Spende");

    Buchung buchung = createBuchung("120.00");

    Buchung rest = SplitbuchungUtil.autoSplit(buchung, soll, false);

    assertNotNull(rest);

    assertEquals(0, rest.getBetrag().compareTo(new BigDecimal("20.00")));
  }

  @Test
  void testAutoSplitNegativeAmount() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);
    setEinstellung(Property.SPLITPOSITIONZWECK, true);

    Buchungsart ba1 = createBuchungsart("100");
    Buchungsart ba2 = createBuchungsart("200");

    Sollbuchung soll = createSollbuchung("-100.00");

    createPosition(soll, ba1, "-60.00", "Beitrag");
    createPosition(soll, ba2, "-40.00", "Spende");

    Buchung buchung = createBuchung("-100.00");

    Buchung rest = SplitbuchungUtil.autoSplit(buchung, soll, false);

    assertNull(rest);
    assertNotNull(buchung.getSplitId());
  }

  @Test
  void testAutoSplitFallback() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);

    Sollbuchung soll = createSollbuchung("100.00");

    Buchungsart ba = createBuchungsart("100");

    createPosition(soll, ba, "100.00", "Beitrag");

    Buchung buchung = createBuchung("100.00");

    // Eine fehlende Buchungsart in der zweiten Position erzwingt
    // einen Fehler beim Zusammenfassen.
    SollbuchungPosition position = createObject(SollbuchungPosition.class);

    position.setSollbuchung(soll.getID());
    position.setBetrag(new BigDecimal("10.00"));
    position.store();

    // Ohne Fallback muss die Exception weitergereicht werden.
    assertThrows(ApplicationException.class,
        () -> SplitbuchungUtil.autoSplit(buchung, soll, false));
  }

  @Test
  void testAutoSplitFallbackEnabled() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);

    Sollbuchung soll = createSollbuchung("100.00");

    Buchungsart ba = createBuchungsart("100");

    SollbuchungPosition position = createObject(SollbuchungPosition.class);

    position.setSollbuchung(soll.getID());
    position.setBetrag(new BigDecimal("100.00"));
    position.store();

    Buchung buchung = createBuchung("100.00");

    assertDoesNotThrow(() -> SplitbuchungUtil.autoSplit(buchung, soll, true));

    assertEquals(ba.getID(), buchung.getBuchungsartId());
  }

  @Test
  void testAutoSplitAlreadySplit() throws Exception
  {
    setEinstellung(Property.STEUERINBUCHUNG, false);
    setEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG, false);
    setEinstellung(Property.SPLITPOSITIONZWECK, true);

    Buchungsart ba1 = createBuchungsart("100");
    Buchungsart ba2 = createBuchungsart("200");

    Sollbuchung soll = createSollbuchung("100.00");

    createPosition(soll, ba1, "60.00", "Beitrag");
    createPosition(soll, ba2, "40.00", "Spende");

    Buchung buchung = createBuchung("100.00");

    SplitbuchungUtil.autoSplit(buchung, soll, false);

    Buchung neuGeladen = Einstellungen.getDBService()
        .createObject(Buchung.class, buchung.getID());

    assertNotNull(neuGeladen.getSplitId());

    Sollbuchung soll2 = createSollbuchung("100.00");

    createPosition(soll2, ba1, "30.00", "Beitrag");
    createPosition(soll2, ba2, "70.00", "Spende");

    assertDoesNotThrow(
        () -> SplitbuchungUtil.autoSplit(neuGeladen, soll2, false));
  }
}
