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
package de.jost_net.JVerein.gui.action;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.control.MailVorlageControl;
import de.jost_net.JVerein.gui.dialogs.MailVorlagenAuswahlDialog;
import de.jost_net.JVerein.gui.view.MailDetailView;
import de.jost_net.JVerein.io.Adressbuch.Adressaufbereitung;
import de.jost_net.JVerein.rmi.Mail;
import de.jost_net.JVerein.rmi.MailEmpfaenger;
import de.jost_net.JVerein.rmi.MailVorlage;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.dialogs.YesNoDialog;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class MitgliedMailSendenAction implements Action
{

  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    try
    {
      List<Mitglied> mitgl = new ArrayList<>();
      List<MailEmpfaenger> empf = new ArrayList<>();

      if (context instanceof Mitglied mitglied)
      {
        mitgl.add(mitglied);
      }
      else if (context instanceof Mitglied[] mitglieder)
      {
        mitgl.addAll(Arrays.asList(mitglieder));
      }
      else if (context instanceof Veranstaltung veranstaltung)
      {
        mitgl.addAll(Arrays.asList(veranstaltung.getMitglieder()));
      }
      else if (context instanceof Veranstaltung[] veranstaltungen)
      {
        Map<Integer, Mitglied> mitgliederMap = new HashMap<>();
        for (Veranstaltung veranstaltung : veranstaltungen)
        {
          for (Mitglied m : veranstaltung.getMitglieder())
          {
            // Es könnte das gleiche Mitglied in mehreren Veranstaltungen geben
            if (!mitgliederMap.containsKey(Integer.valueOf(m.getID())))
            {
              mitgliederMap.put(Integer.valueOf(m.getID()), m);
            }
          }
        }
        mitgl = new ArrayList<Mitglied>(mitgliederMap.values());
      }
      else if (context instanceof Teilnehmer teilnehmer)
      {
        mitgl.add(teilnehmer.getMitglied());
      }
      else if (context instanceof Teilnehmer[] teilnehmerArray)
      {
        for (Teilnehmer teilnehmer : teilnehmerArray)
        {
          mitgl.add(teilnehmer.getMitglied());
        }
      }
      else
      {
        throw new ApplicationException("Keinen Empfänger ausgewählt");
      }

      StringBuilder mitgliederohnemail = new StringBuilder();
      for (Mitglied mitglied : mitgl)
      {
        MailEmpfaenger me = (MailEmpfaenger) Einstellungen.getDBService()
            .createObject(MailEmpfaenger.class, null);
        if (mitglied.getEmail() == null || mitglied.getEmail().length() == 0)
        {
          if (mitgliederohnemail.length() > 0)
          {
            mitgliederohnemail.append(", ");
          }
          mitgliederohnemail
              .append(Adressaufbereitung.getNameVorname(mitglied));
        }
        else
        {
          me.setMitglied(mitglied);
          me.setEmail(mitglied.getEmail());
          empf.add(me);
        }
      }
      if (mitgliederohnemail.length() > 0)
      {
        YesNoDialog d = new YesNoDialog(YesNoDialog.POSITION_CENTER);
        d.setTitle("Mail senden");
        d.setText("Folgende Mitglieder haben keine Mail-Adresse:"
            + mitgliederohnemail.toString() + "\nWeiter?");

        Boolean choice = (Boolean) d.open();
        if (!choice.booleanValue())
        {
          return;
        }
      }
      MailVorlagenAuswahlDialog mvad = new MailVorlagenAuswahlDialog(
          new MailVorlageControl(null),
          MailVorlagenAuswahlDialog.POSITION_CENTER, true);
      Mail mail = (Mail) Einstellungen.getDBService().createObject(Mail.class,
          null);

      MailVorlage mv = mvad.open();
      if (!mvad.getAbort())
      {
        if (mv != null)
        {
          mail.setBetreff(mv.getBetreff());
          mail.setTxt(mv.getTxt());
        }
        mail.setEmpfaenger(empf);
        GUI.startView(MailDetailView.class.getName(), mail);
      }

    }
    catch (OperationCanceledException oce)
    {
      throw oce;
    }
    catch (Exception e)
    {
      Logger.error("Fehler", e);
      GUI.getStatusBar()
          .setErrorText("Fehler bei der Erzeugung der neuen Mail");
    }
  }
}
