package de.jost_net.JVerein.gui.action;

import java.rmi.RemoteException;

import de.jost_net.JVerein.rmi.Buchung;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.datasource.rmi.ObjectNotFoundException;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.hbci.HBCI;
import de.willuhn.jameica.hbci.gui.action.UmsatzDetail;
import de.willuhn.jameica.hbci.rmi.Umsatz;
import de.willuhn.jameica.system.Application;
import de.willuhn.util.ApplicationException;

public class HibiscusUmsatzAnzeigenAction implements Action
{
  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    if (!(context instanceof Buchung))
    {
      throw new ApplicationException("Keine Buchung ausgewählt.");
    }

    Integer id;
    try
    {
      id = ((Buchung) context).getUmsatzid();
    }
    catch (RemoteException e)
    {
      throw new ApplicationException("Umsatz-ID konnte nicht gelesen werden.", e);
    }
    if (id == null || id <= 0)
    {
      throw new ApplicationException("Dieser Buchung ist kein Hibiscus-Umsatz zugeordnet.");
    }

    Umsatz umsatz;
    try
    {
      DBService service = (DBService) Application.getServiceFactory()
          .lookup(HBCI.class, "database");
      umsatz = service.createObject(Umsatz.class, id.toString());
    }
    catch (ObjectNotFoundException e)
    {
      throw new ApplicationException("Der Hibiscus-Umsatz " + id + " wurde nicht gefunden.", e);
    }
    catch (Exception e)
    {
      throw new ApplicationException("Der Hibiscus-Umsatz konnte nicht geladen werden.", e);
    }
    if (umsatz == null)
    {
      throw new ApplicationException("Der Hibiscus-Umsatz " + id + " wurde nicht gefunden.");
    }
    new UmsatzDetail().handleAction(umsatz);
  }
}
