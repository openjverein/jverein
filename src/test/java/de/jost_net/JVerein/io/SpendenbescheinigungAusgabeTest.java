package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.Adressblatt;
import de.jost_net.JVerein.keys.Ausgabeart;
import de.jost_net.JVerein.rmi.Spendenbescheinigung;
import de.jost_net.JVerein.util.SpendenbescheinigungUtil;
import de.willuhn.jameica.system.Settings;
import de.willuhn.util.ApplicationException;

class SpendenbescheinigungAusgabeTest
{
  @Test
  void unterschriftWirdBeiMehrerenGeldspendenNurEinmalGeprueft() throws Exception
  {
    Spendenbescheinigung sachspende = spende(false);
    Spendenbescheinigung geldspende = spende(true);
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class);
        MockedStatic<SpendenbescheinigungUtil> util = Mockito.mockStatic(SpendenbescheinigungUtil.class))
    {
      SpendenbescheinigungAusgabe ausgabe = spy(new SpendenbescheinigungAusgabe("", Adressblatt.OHNE_ADRESSBLATT));
      doReturn(false).when(ausgabe).checkVersendet(any(), any());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.UNTERSCHRIFTDRUCKEN)).thenReturn(true);
      ausgabe.aufbereiten(new ArrayList<>(Arrays.asList(sachspende, geldspende, geldspende)),
          Ausgabeart.PDF, "", "", false, false, false);

      util.verify(SpendenbescheinigungUtil::getUnterschriftImage, times(1));
    }
  }

  @Test
  void unterschriftWirdOhneGeldspendeOderBeiDeaktiviertemDruckNichtGeprueft() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class);
        MockedStatic<SpendenbescheinigungUtil> util = Mockito.mockStatic(SpendenbescheinigungUtil.class))
    {
      SpendenbescheinigungAusgabe ausgabe = spy(new SpendenbescheinigungAusgabe("", Adressblatt.OHNE_ADRESSBLATT));
      doReturn(false).when(ausgabe).checkVersendet(any(), any());
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.UNTERSCHRIFTDRUCKEN)).thenReturn(true);

      ausgabe.aufbereiten(new ArrayList<>(Arrays.asList(spende(false))), Ausgabeart.PDF, "", "", false, false, false);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.UNTERSCHRIFTDRUCKEN)).thenReturn(false);
      ausgabe.aufbereiten(new ArrayList<>(Arrays.asList(spende(true))), Ausgabeart.PDF, "", "", false, false, false);

      util.verifyNoInteractions();
    }
  }

  @Test
  void ungueltigeUnterschriftVerhindertAusgabe() throws Exception
  {
    try (MockedConstruction<Settings> settings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> einstellungen = Mockito.mockStatic(Einstellungen.class))
    {
      SpendenbescheinigungAusgabe ausgabe = spy(new SpendenbescheinigungAusgabe("", Adressblatt.OHNE_ADRESSBLATT));
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.UNTERSCHRIFTDRUCKEN)).thenReturn(true);
      einstellungen.when(() -> Einstellungen.getEinstellung(Property.UNTERSCHRIFT)).thenReturn("kein Bild");

      assertThrows(ApplicationException.class, () -> ausgabe.aufbereiten(new ArrayList<>(Arrays.asList(spende(true))),
          Ausgabeart.PDF, "", "", false, false, false));
      verify(ausgabe, never()).checkVersendet(any(), any());
    }
  }

  private Spendenbescheinigung spende(boolean geldspende) throws Exception
  {
    Spendenbescheinigung spende = mock(Spendenbescheinigung.class);
    doReturn(geldspende).when(spende).isEchteGeldspende();
    doReturn(new Date()).when(spende).getBescheinigungsdatum();
    return spende;
  }
}
