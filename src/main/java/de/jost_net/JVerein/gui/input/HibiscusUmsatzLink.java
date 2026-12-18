package de.jost_net.JVerein.gui.input;

import de.jost_net.JVerein.gui.action.HibiscusUmsatzAnzeigenAction;
import de.jost_net.JVerein.rmi.Buchung;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.LinkInput;
import de.willuhn.util.ApplicationException;

public final class HibiscusUmsatzLink
{
  private HibiscusUmsatzLink()
  {
  }

  public static LinkInput create(Buchung buchung, int umsatzId)
  {
    LinkInput link = new LinkInput("<a>" + umsatzId + "</a>");
    link.setData(Input.DATAKEY_TOOLTIP, "Hibiscus-Umsatz anzeigen");
    link.addListener(event -> {
      try
      {
        new HibiscusUmsatzAnzeigenAction().handleAction(buchung);
      }
      catch (ApplicationException e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
      }
    });
    return link;
  }
}
