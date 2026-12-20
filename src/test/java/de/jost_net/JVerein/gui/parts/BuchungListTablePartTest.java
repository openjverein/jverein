package de.jost_net.JVerein.gui.parts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.rmi.Buchung;
import de.willuhn.jameica.gui.parts.table.Feature;
import de.willuhn.jameica.gui.parts.table.FeatureSummary;
import de.willuhn.jameica.gui.util.SWTUtil;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Settings;
import de.willuhn.util.I18N;

@ResourceLock("JVerein-Application")
class BuchungListTablePartTest
{
  @Test
  void replacingItemsCalculatesSummaryOnceAndKeepsOtherEvents() throws Exception
  {
    try (MockedStatic<Application> application = Mockito.mockStatic(Application.class);
        MockedStatic<SWTUtil> swt = Mockito.mockStatic(SWTUtil.class);
        MockedConstruction<Settings> hostSettings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> settings = Mockito.mockStatic(Einstellungen.class))
    {
      application.when(Application::getI18n).thenReturn(mock(I18N.class));
      settings.when(() -> Einstellungen.getEinstellung(Property.OPTIERT))
          .thenReturn(false);
      TestTable table = new TestTable();
      FeatureSummary summary = mock(FeatureSummary.class);
      when(summary.onEvent(any())).thenCallRealMethod();
      table.addFeature(summary);
      AddedEvents addedEvents = new AddedEvents();
      table.addFeature(addedEvents);
      Buchung first = buchung("10.00");
      Buchung second = buchung("20.00");
      Buchung third = buchung("30.00");

      table.replaceItems(List.of(first, second, third));

      assertEquals(3, addedEvents.count);
      verify(first, times(1)).getBetrag();
      verify(second, times(1)).getBetrag();
      verify(third, times(1)).getBetrag();
      ArgumentCaptor<Feature.Context> context = ArgumentCaptor.forClass(Feature.Context.class);
      verify(summary).handleEvent(Mockito.eq(Feature.Event.REFRESH), context.capture());
      String text = (String) context.getValue().addon.get(FeatureSummary.CTX_KEY_TEXT);
      assertTrue(text.contains(
          Einstellungen.BIGDECIMALFORMAT.format(new BigDecimal("60.00"))));

      table.addItem(buchung("5.00"));
      verify(summary).handleEvent(Mockito.eq(Feature.Event.ADDED), any());
      verify(first, times(2)).getBetrag();

      table.replaceItems(List.of());
      assertEquals(0, table.size());
      verify(summary, times(2)).handleEvent(Mockito.eq(Feature.Event.REFRESH), any());
    }
  }

  @Test
  void restoresSummaryWhenAddingFails() throws Exception
  {
    try (MockedStatic<Application> application = Mockito.mockStatic(Application.class);
        MockedStatic<SWTUtil> swt = Mockito.mockStatic(SWTUtil.class);
        MockedConstruction<Settings> hostSettings = Mockito.mockConstruction(Settings.class);
        MockedStatic<Einstellungen> settings = Mockito.mockStatic(Einstellungen.class))
    {
      application.when(Application::getI18n).thenReturn(mock(I18N.class));
      settings.when(() -> Einstellungen.getEinstellung(Property.OPTIERT))
          .thenReturn(false);
      TestTable table = new TestTable();
      FeatureSummary summary = mock(FeatureSummary.class);
      when(summary.onEvent(any())).thenCallRealMethod();
      table.addFeature(summary);
      Buchung failing = buchung("10.00");
      doThrow(new RemoteException("store listener")).when(failing)
          .addStoreListener(any());

      assertThrows(RemoteException.class, () -> table.replaceItems(List.of(failing)));
      assertSame(summary, table.getFeature(FeatureSummary.class));
      verify(summary).handleEvent(Mockito.eq(Feature.Event.REFRESH), any());
    }
  }

  private static Buchung buchung(String value) throws RemoteException
  {
    Buchung buchung = mock(Buchung.class);
    BigDecimal amount = new BigDecimal(value);
    when(buchung.getBetrag()).thenReturn(amount);
    when(buchung.getNetto()).thenReturn(amount);
    return buchung;
  }

  private static class TestTable extends BuchungListTablePart
  {
    TestTable()
    {
      super(List.of(), null);
    }

    @Override
    public void addItem(Object object, int index, boolean checked)
        throws RemoteException
    {
      super.addItem(object, index, checked);
      featureEvent(Feature.Event.ADDED, object);
    }
  }

  private static class AddedEvents implements Feature
  {
    private int count;

    @Override
    public boolean onEvent(Event event)
    {
      return event == Event.ADDED;
    }

    @Override
    public void handleEvent(Event event, Context context)
    {
      count++;
    }
  }
}
