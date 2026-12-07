/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without 
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See 
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 **********************************************************************/
package de.jost_net.JVerein.server.DDLTool.Updates;

import java.sql.Connection;

import de.jost_net.JVerein.server.DDLTool.AbstractDDLUpdate;
import de.jost_net.JVerein.server.DDLTool.Column;
import de.jost_net.JVerein.server.DDLTool.Index;
import de.jost_net.JVerein.server.DDLTool.Table;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class Update0523 extends AbstractDDLUpdate
{
  public Update0523(String driver, ProgressMonitor monitor, Connection conn)
  {
    super(driver, monitor, conn);
  }

  @Override
  public void run() throws ApplicationException
  {

    Table art = new Table("veranstaltungsart");
    Column kpa = new Column("id", COLTYPE.BIGINT, 19, null, true, true);
    art.add(kpa);
    art.setPrimaryKey(kpa);
    art.add(new Column("bezeichnung", COLTYPE.VARCHAR, 50, null, true, false));
    execute(this.createTable(art));

    Table v = new Table("veranstaltung");
    Column kpv = new Column("id", COLTYPE.BIGINT, 19, null, true, true);
    v.add(kpv);
    v.setPrimaryKey(kpv);
    v.add(new Column("von", COLTYPE.DATE, 1, null, true, false));
    v.add(new Column("bis", COLTYPE.DATE, 1, null, true, false));
    v.add(new Column("veranstalter", COLTYPE.VARCHAR, 50, null, false, false));
    v.add(new Column("bezeichnung", COLTYPE.VARCHAR, 50, null, true, false));
    v.add(new Column("kommentar", COLTYPE.VARCHAR, 50, null, false, false));
    v.add(new Column("betrag", COLTYPE.DECIMAL, 15, null, false, false));
    Column col = new Column("art", COLTYPE.BIGINT, 19, null, false, false);
    v.add(col);
    execute(this.createTable(v));

    Index idx = new Index("ixVeranstaltungVeranstaltungsart", false);
    idx.add(col);
    execute(idx.getCreateIndex("veranstaltung"));
    execute(
        createForeignKey("fkVeranstaltungVeranstaltungsart", "veranstaltung",
            "art", "veranstaltungsart", "id", "RESTRICT", "NO ACTION"));

    Table tlnt = new Table("teilnehmer");
    Column pk = new Column("id", COLTYPE.BIGINT, 19, null, true, true);
    tlnt.add(pk);
    tlnt.setPrimaryKey(pk);
    Column mitglied = new Column("mitglied", COLTYPE.BIGINT, 4, null, true,
        false);
    tlnt.add(mitglied);
    Column veranstaltung = new Column("veranstaltung", COLTYPE.BIGINT, 4, null,
        true, false);
    tlnt.add(veranstaltung);
    tlnt.add(new Column("kommentar", COLTYPE.VARCHAR, 50, null, false, false));
    execute(this.createTable(tlnt));

    Index idx1 = new Index("ixTeilnehmerMitglied", false);
    idx1.add(mitglied);
    execute(idx1.getCreateIndex("teilnehmer"));
    execute(createForeignKey("fkTeilnehmerMitglied", "teilnehmer", "mitglied",
        "mitglied", "id", "CASCADE", "NO ACTION"));

    Index idx2 = new Index("ixTeilnehmerVeranstaltung", false);
    idx2.add(veranstaltung);
    execute(idx2.getCreateIndex("teilnehmer"));
    execute(createForeignKey("fkTeilnehmerVeranstaltung", "teilnehmer",
        "veranstaltung", "veranstaltung", "id", "CASCADE", "NO ACTION"));

  }
}
