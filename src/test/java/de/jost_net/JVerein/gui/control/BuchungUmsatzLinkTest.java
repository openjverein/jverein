package de.jost_net.JVerein.gui.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.server.SplitBuchung;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.IntegerInput;
import de.willuhn.jameica.gui.input.LinkInput;
import de.willuhn.jameica.system.Application;
import de.willuhn.util.I18N;

@ResourceLock("JVerein-Application")
class BuchungUmsatzLinkTest
{
  @Test
  void umsatzIdIstEinLinkAusserBeiSplitbearbeitung() throws Exception
  {
    try (MockedStatic<Application> application = mockStatic(Application.class))
    {
      application.when(Application::getI18n).thenReturn(mock(I18N.class));
      Buchung buchung = mock(Buchung.class);
      when(buchung.getUmsatzid()).thenReturn(42);
      Input input = control(buchung).getUmsatzid();

      assertInstanceOf(LinkInput.class, input);
      assertEquals("<a>42</a>", input.getValue());

      when(buchung.getSplitbuchung()).thenReturn(mock(SplitBuchung.class));
      input = control(buchung).getUmsatzid();
      assertInstanceOf(IntegerInput.class, input);
      assertFalse(input.isEnabled());
    }
  }

  private BuchungDetailControl control(Buchung buchung) throws Exception
  {
    BuchungDetailControl control = mock(BuchungDetailControl.class, CALLS_REAL_METHODS);
    doReturn(buchung).when(control).getBuchung();
    return control;
  }
}
