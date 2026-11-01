
package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.willuhn.util.ApplicationException;

class SplitbuchungUtilTest
{
  // @ExtendWith(MockitoExtension.class)
  // @Mock
  // private JVereinDBService dbService;
  //
  // @Mock
  // private DBIterator<Buchung> iterator;
  //
  // @Mock
  // private Buchung hauptbuchung;
  //
  // @Mock
  // private Buchung neueBuchung;
  //
  // private MockedStatic<Einstellungen> einstellungenMock;
  //
  // @BeforeEach
  // void setUp() throws Exception
  // {
  // einstellungenMock = Mockito.mockStatic(Einstellungen.class);
  //
  // einstellungenMock.when(Einstellungen::getDBService)
  // .thenReturn(dbService);
  //
  // when(dbService.createList(Buchung.class))
  // .thenReturn(iterator);
  //
  // when(dbService.createObject(Buchung.class, null))
  // .thenReturn(neueBuchung);
  // }
  //
  // @AfterEach
  // void tearDown()
  // {
  // einstellungenMock.close();
  // }

  // @Test
  // void testKonstruktorLaedtVorhandeneSplitbuchungen() throws Exception
  // {
  // when(hauptbuchung.getID()).thenReturn("123");
  // when(hauptbuchung.getSplitId()).thenReturn(null);
  //
  // when(iterator.hasNext())
  // .thenReturn(true, false);
  //
  // Buchung vorhandeneGegenbuchung = mock(Buchung.class);
  //
  // when(iterator.next()).thenReturn(vorhandeneGegenbuchung);
  //
  // SplitBuchung split = new SplitBuchung(hauptbuchung);
  //
  // assertEquals(2, split.getBuchungen().size());
  //
  // verify(iterator).addFilter("splitid = ?", "123");
  // }
  //
  private MockedStatic<Einstellungen> mockEinstellungen(boolean steuer,
      boolean klasse, boolean zweck)
  {
    MockedStatic<Einstellungen> einstellungen = mockStatic(Einstellungen.class);

    einstellungen
        .when(() -> Einstellungen.getEinstellung(Property.STEUERINBUCHUNG))
        .thenReturn(steuer);

    einstellungen.when(
        () -> Einstellungen.getEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG))
        .thenReturn(klasse);

    einstellungen
        .when(() -> Einstellungen.getEinstellung(Property.SPLITPOSITIONZWECK))
        .thenReturn(zweck);

    return einstellungen;
  }

  private SollbuchungPosition position(Long buchungsart, BigDecimal betrag)
      throws RemoteException
  {
    SollbuchungPosition p = mock(SollbuchungPosition.class);
    when(p.getBuchungsartId()).thenReturn(buchungsart);
    when(p.getBetrag()).thenReturn(betrag);
    return p;
  }

  private Sollbuchung sollbuchung(BigDecimal betrag, BigDecimal istSumme,
      SollbuchungPosition... positionen) throws RemoteException
  {
    Sollbuchung sollb = mock(Sollbuchung.class);

    when(sollb.getBetrag()).thenReturn(betrag);
    when(sollb.getIstSumme()).thenReturn(istSumme);
    when(sollb.getSollbuchungPositionList()).thenReturn(List.of(positionen));
    when(sollb.getBuchungList()).thenReturn(List.of());

    return sollb;
  }

  private Buchung buchung(BigDecimal betrag) throws RemoteException
  {
    Buchung b = mock(Buchung.class);

    when(b.getBetrag()).thenReturn(betrag);
    when(b.getSplitTyp()).thenReturn(null);

    return b;
  }

  @Test
  void autoSplit_nullSollbuchung() throws Exception
  {
    Buchung b = buchung(new BigDecimal("100.00"));

    Buchung result = SplitbuchungUtil.autoSplit(b, null, false);

    assertNull(result);
    verify(b).setSollbuchung(null);
    verify(b).store();
  }

  @Test
  void autoSplit_leereSollpositionen() throws Exception
  {
    try (MockedStatic<Einstellungen> einstellungen = mockEinstellungen(false,
        false, false))
    {
      Buchung b = buchung(new BigDecimal("100.00"));
      Sollbuchung sollb = sollbuchung(new BigDecimal("100.00"),
          BigDecimal.ZERO);

      assertThrows(ApplicationException.class,
          () -> SplitbuchungUtil.autoSplit(b, sollb, false));

      verify(b, never()).store();
    }
  }

  @Test
  void autoSplit_einePositionGleicherBetrag() throws Exception
  {
    try (MockedStatic<Einstellungen> einstellungen = mockEinstellungen(false,
        false, false))
    {
      Buchung b = buchung(new BigDecimal("100.00"));

      Sollbuchung sollb = sollbuchung(new BigDecimal("100.00"), BigDecimal.ZERO,
          position(1L, new BigDecimal("100.00")));

      Buchung result = SplitbuchungUtil.autoSplit(b, sollb, false);

      assertNull(result);

      verify(b).setBuchungsartId(1L);
      verify(b).setSollbuchung(sollb);
      verify(b).store();
    }
  }

  @Test
  void autoSplit_einePositionMitBereitsGezahltemTeilbetrag() throws Exception
  {
    try (MockedStatic<Einstellungen> einstellungen = mockEinstellungen(false,
        false, false))
    {
      Buchung b = buchung(new BigDecimal("60.00"));

      Sollbuchung sollb = sollbuchung(new BigDecimal("100.00"),
          new BigDecimal("40.00"), position(1L, new BigDecimal("100.00")));

      Buchung result = SplitbuchungUtil.autoSplit(b, sollb, false);

      assertNull(result);

      verify(b).setSollbuchung(sollb);
      verify(b).store();
    }
  }

  @Test
  void autoSplit_buchungsartWirdNichtUeberschrieben() throws Exception
  {
    try (MockedStatic<Einstellungen> einstellungen = mockEinstellungen(false,
        false, false))
    {
      Buchung b = buchung(new BigDecimal("100.00"));
      when(b.getBuchungsartId()).thenReturn(99L);

      Sollbuchung sollb = sollbuchung(new BigDecimal("100.00"), BigDecimal.ZERO,
          position(1L, new BigDecimal("100.00")));

      SplitbuchungUtil.autoSplit(b, sollb, false);

      verify(b, never()).setBuchungsartId(1L);
      verify(b).store();
    }
  }

  @Test
  void autoSplit_buchungsartWirdBeiNullUebernommen() throws Exception
  {
    try (MockedStatic<Einstellungen> einstellungen = mockEinstellungen(false,
        false, false))
    {
      Buchung b = buchung(new BigDecimal("100.00"));
      when(b.getBuchungsartId()).thenReturn(null);

      Sollbuchung sollb = sollbuchung(new BigDecimal("100.00"), BigDecimal.ZERO,
          position(1L, new BigDecimal("100.00")));

      SplitbuchungUtil.autoSplit(b, sollb, false);

      verify(b).setBuchungsartId(1L);
    }
  }
}
