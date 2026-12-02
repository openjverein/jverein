package de.jost_net.JVerein.gui.navigation;

import java.rmi.RemoteException;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.action.AboutAction;
import de.jost_net.JVerein.gui.action.AbrechnungAction;
import de.jost_net.JVerein.gui.action.BelegCheckAction;
import de.jost_net.JVerein.gui.action.LizenzAction;
import de.jost_net.JVerein.gui.action.MitgliedDetailAction;
import de.jost_net.JVerein.gui.action.NewAction;
import de.jost_net.JVerein.gui.view.AbrechnungslaufListeView;
import de.jost_net.JVerein.gui.view.BuchungDetailView;
import de.jost_net.JVerein.gui.view.BuchungListeView;
import de.jost_net.JVerein.gui.view.MitgliedListeView;
import de.jost_net.JVerein.rmi.Buchung;
import de.willuhn.jameica.gui.MenuItem;
import de.willuhn.jameica.gui.extension.Extendable;
import de.willuhn.jameica.gui.extension.Extension;
import de.willuhn.logging.Logger;

public class JVereinMenue implements Extension
{

  @Override
  public void extend(Extendable extendable)
  {
    MenuItem jverein = (MenuItem) extendable;
    try
    {
      jverein.addChild(new JVereinMenueItem(jverein, "Über", new AboutAction(),
          "gtk-info.png"));
      jverein.addChild(new JVereinMenueItem(jverein, "Lizenzinformationen",
          new LizenzAction(), "text-x-generic.png"));

      jverein.addChild(new JVereinMenueItem(jverein, "-", null, null));

      jverein.addChild(new JVereinMenueItem(jverein, "Mitglieder",
              new NavigationShortcutAction(MitgliedListeView.class), "user-friends.png",
              "CTRL+ALT+M"));
      jverein.addChild(new JVereinMenueItem(jverein, "Neues Mitglied",
          new MitgliedDetailAction(), "user-friends.png", "ALT+M"));
      jverein.addChild(new JVereinMenueItem(jverein, "-", null, null));

      jverein.addChild(new JVereinMenueItem(jverein, "Buchungen",
              new NavigationShortcutAction(BuchungListeView.class), "emblem-documents.png",
              "CTRL+ALT+B"));
      jverein.addChild(new JVereinMenueItem(jverein, "Neue Buchung",
          new NewAction(BuchungDetailView.class, Buchung.class),
          "emblem-documents.png", "ALT+B"));
      jverein.addChild(new JVereinMenueItem(jverein, "-", null, null));

      jverein.addChild(new JVereinMenueItem(jverein, "Abrechnungsläufe",
              new NavigationShortcutAction(AbrechnungslaufListeView.class), "calculator.png",
              "CTRL+ALT+A"));
      jverein.addChild(new JVereinMenueItem(jverein, "Neuer Abrechnungslauf",
          new AbrechnungAction(), "calculator.png", "ALT+A"));

      if ((Boolean) Einstellungen
          .getEinstellung(Property.DOKUMENTENSPEICHERUNG))
      {
        JVereinMenueItem erweitert = new JVereinMenueItem(jverein, "Erweitert",
            null, "wrench.png");

        erweitert.addChild(new JVereinMenueItem(erweitert, "Belege prüfen",
            new BelegCheckAction(), "emblem-documents.png"));

        jverein.addChild(erweitert);
      }
    }
    catch (RemoteException e)
    {
      Logger.error("Fehler beim Aufbau des JVerein-Menüs", e);
    }
  }

}
