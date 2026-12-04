import runpy, re, html
from pathlib import Path
from docx import Document
from docx.shared import Inches, Pt, Cm, RGBColor
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.enum.text import WD_ALIGN_PARAGRAPH
from reportlab.pdfgen.canvas import Canvas
import pypdfium2 as pdfium

ns=runpy.run_path(str(Path(__file__).with_name('build_report.py')))
root=ns['ROOT'];assets=ns['ASSET']
for kind,height in [('architecture',98),('userflow',63),('erd',175)]:
 path=assets/f'{kind}.pdf';c=Canvas(str(path),pagesize=(509,height))
 ns['draw_diagram'](c,kind,0,height-3);c.save()
 pdf=pdfium.PdfDocument(str(path));pdf[0].render(scale=2.5).to_pil().save(assets/f'{kind}.png')

doc=Document();sec=doc.sections[0]
sec.page_width=Cm(21);sec.page_height=Cm(29.7)
sec.top_margin=Cm(1.5);sec.bottom_margin=Cm(1.5);sec.left_margin=Cm(1.5);sec.right_margin=Cm(1.5)
sec.header_distance=Cm(.5);sec.footer_distance=Cm(.6)
def font(style,size,bold=False):
 s=doc.styles[style];s.font.name='맑은 고딕';s.font.size=Pt(size);s.font.bold=bold;s.font.color.rgb=RGBColor(0,0,0)
 s.element.rPr.rFonts.set(qn('w:eastAsia'),'맑은 고딕')
 s.paragraph_format.space_after=Pt(4);s.paragraph_format.line_spacing=Pt(size*1.4)
font('Normal',9.2);font('Title',23,True);font('Subtitle',10);font('Heading 1',12,True);font('Heading 2',10.5,True)
for name in ['Heading 1','Heading 2']:
 doc.styles[name].paragraph_format.space_before=Pt(7);doc.styles[name].paragraph_format.space_after=Pt(5)
doc.styles['Title'].paragraph_format.space_after=Pt(8)
def clean(text):return html.unescape(re.sub('<[^>]*>','',text.replace('<br/>','\n')))
def p(text,style='Normal',size=None):
 o=doc.add_paragraph(clean(text),style)
 if size:
  for r in o.runs:r.font.size=Pt(size)
 return o
def table(headers,rows,widths):
 t=doc.add_table(rows=1,cols=len(headers));t.autofit=False
 total=sum(widths)
 for cell,head,ww in zip(t.rows[0].cells,headers,widths):
  cell.width=Cm(18*ww/total);cell.text=head
  sh=OxmlElement('w:shd');sh.set(qn('w:fill'),'EAF0F5');cell._tc.get_or_add_tcPr().append(sh)
  for r in cell.paragraphs[0].runs:r.bold=True
 repeat=OxmlElement('w:tblHeader');t.rows[0]._tr.get_or_add_trPr().append(repeat)
 for row in rows:
  cells=t.add_row().cells
  for cell,txt,ww in zip(cells,row,widths):cell.width=Cm(18*ww/total);cell.text=txt
 for row in t.rows:
  no=OxmlElement('w:cantSplit');row._tr.get_or_add_trPr().append(no)
  for cell in row.cells:
   for par in cell.paragraphs:
    par.paragraph_format.space_after=Pt(3);par.paragraph_format.space_before=Pt(3);par.paragraph_format.line_spacing=1.04
    for r in par.runs:r.font.size=Pt(8.1)
   pr=cell._tc.get_or_add_tcPr();b=OxmlElement('w:tcBorders');bottom=OxmlElement('w:bottom');bottom.set(qn('w:val'),'single');bottom.set(qn('w:sz'),'3');bottom.set(qn('w:color'),'CFD6DF');b.append(bottom);pr.append(b)
 doc.add_paragraph().paragraph_format.space_after=Pt(0)

for i,(title,blocks) in enumerate(ns['pages']):
 if i:doc.add_page_break()
 for b in blocks:
  kind=b[0]
  if kind=='p':
   st={'title':'Title','h':'Heading 1'}.get(b[2],'Normal')
   p(b[1],st,8.5 if b[2]=='small' else None)
  elif kind=='table':table(b[1],b[2],b[3])
  elif kind=='diagram':
   par=doc.add_paragraph();par.paragraph_format.space_after=Pt(4);par.add_run().add_picture(str(assets/f'{b[1]}.png'),width=Cm(18))
  elif kind=='images_pair':
   par=doc.add_paragraph();par.paragraph_format.space_after=Pt(3)
   par.add_run().add_picture(str(assets/b[1]),width=Cm(8.3));par.add_run('  ');par.add_run().add_picture(str(assets/b[2]),width=Cm(8.3))
  elif kind=='image':
   par=doc.add_paragraph();par.paragraph_format.space_after=Pt(3);par.add_run().add_picture(str(assets/b[1]),width=Cm(15.6));p(b[2],size=8.3)

footer=sec.footer.paragraphs[0];footer.alignment=WD_ALIGN_PARAGRAPH.RIGHT
footer.add_run('RepoNote  |  ')
f=OxmlElement('w:fldSimple');f.set(qn('w:instr'),'PAGE');footer._p.append(f)
for r in footer.runs:r.font.size=Pt(8)
doc.core_properties.title='RepoNote 1차 설계보고서';doc.core_properties.author='김원진, 기수영'
doc.core_properties.comments=''
for element in [doc.element,*[s.element for s in doc.styles]]:
 for border in list(element.iter(qn('w:pBdr'))):border.getparent().remove(border)
for par in doc.element.iter(qn('w:p')):
 pr=par.find(qn('w:pPr'))
 if pr is None:pr=OxmlElement('w:pPr');par.insert(0,pr)
 snap=OxmlElement('w:snapToGrid');snap.set(qn('w:val'),'0');pr.append(snap)
for s in doc.styles:
 rp=s.element.find(qn('w:rPr'))
 if rp is not None:
  rf=rp.find(qn('w:rFonts'))
  if rf is not None:
   for a in ['asciiTheme','hAnsiTheme','eastAsiaTheme','cstheme']:
    if qn('w:'+a) in rf.attrib:del rf.attrib[qn('w:'+a)]
path=root/'RepoNote_Design_Report_I.docx';doc.save(path)
print(path)
