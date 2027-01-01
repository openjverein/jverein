package de.jost_net.JVerein.gui.action;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import de.jost_net.JVerein.rmi.Buchung;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.jameica.hbci.HBCI;
import de.willuhn.jameica.hbci.gui.action.UmsatzDetail;
import de.willuhn.jameica.hbci.rmi.Umsatz;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.ServiceFactory;

class HibiscusUmsatzAnzeigenActionTest
{
  @Test
  void oeffnetDenZugeordnetenUmsatz() throws Exception
  {
    Buchung buchung = mock(Buchung.class);
    when(buchung.getUmsatzid()).thenReturn(42);
    Umsatz umsatz = mock(Umsatz.class);
    DBService service = mock(DBService.class);
    when(service.createObject(Umsatz.class, "42")).thenReturn(umsatz);
    ServiceFactory factory = mock(ServiceFactory.class);
    when(factory.lookup(HBCI.class, "database")).thenReturn(service);

    try (MockedStatic<Application> application = mockStatic(Application.class);
        MockedConstruction<UmsatzDetail> details = mockConstruction(UmsatzDetail.class))
    {
      application.when(Application::getServiceFactory).thenReturn(factory);
      new HibiscusUmsatzAnzeigenAction().handleAction(buchung);
      verify(details.constructed().get(0)).handleAction(umsatz);
    }
  }

}
