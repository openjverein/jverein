/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 *
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.gui.control;

import java.rmi.RemoteException;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.action.EditAction;
import de.jost_net.JVerein.gui.menu.MailMenu;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.view.MailDetailView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Mail;
import de.jost_net.JVerein.util.JVDateFormatDATETIME;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.DateFormatter;
import de.willuhn.jameica.gui.parts.Column;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class MailControl extends FilterControl
{

  private JVereinTablePart mailsList;

  public MailControl(AbstractView view)
  {
    super(view);
  }

  @Override
  public JVereinTablePart getTablePart()
      throws RemoteException, ApplicationException
  {
    if (mailsList != null)
    {
      return mailsList;
    }
    mailsList = new JVereinTablePart(
        Einstellungen.getList(Mail.class, getFilter()), null);
    mailsList.addColumn("Nr", "id-int");
    mailsList.addColumn(getGesperrtColumn(), false);
    mailsList.addColumn("Betreff", "betreff");
    mailsList.addColumn(
        new Column("txt", "Text", v -> v.toString().split("\n")[0]), false);
    mailsList.addColumn("Bearbeitung", "bearbeitung",
        new DateFormatter(new JVDateFormatDATETIME()));
    mailsList.addColumn("Versand", "versand",
        new DateFormatter(new JVDateFormatDATETIME()));
    mailsList.addColumn("Anhänge", "anhaenge");
    mailsList.addColumn(new Column("empfaenger", "Empfänger"), false);
    mailsList.setContextMenu(new MailMenu(mailsList));
    mailsList.setMulti(true);
    mailsList.setAction(new EditAction(MailDetailView.class, mailsList));
    VorZurueckControl.setObjektListe(null, null);
    return mailsList;
  }

  @Override
  protected void TabRefresh() throws ApplicationException
  {
    try
    {
      if (mailsList == null)
      {
        return;
      }
      mailsList.removeAll();
      DBIterator<Mail> mails = Einstellungen.getList(Mail.class, getFilter());
      while (mails.hasNext())
      {
        mailsList.addItem(mails.next());
      }
      mailsList.sort();
    }
    catch (RemoteException e1)
    {
      Logger.error("Fehler", e1);
    }
  }

  @Override
  protected String getTableTitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.MAILS_TITEL, getFilterText(true));
  }

  @Override
  protected String getTableSubtitle() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.MAILS_SUBTITEL, getFilterText(true));
  }

  @Override
  protected String getTableDateiname() throws RemoteException
  {
    return VorlageUtil.getName(VorlageTyp.MAILS_DATEINAME, getFilterText(true));
  }
}
