import json,sys,textwrap
# Použitie: kritika_dump.py <journal.jsonl> <výstupný priečinok>  – nálezy oponentúry a verdikty overenia do súborov
lab={}
for line in open(sys.argv[1]):
    try: o=json.loads(line)
    except Exception: continue
    if o.get('type')=='started': lab[o.get('agentId')]=o.get('label')
    if o.get('type')=='result':
        r=o.get('result') or {}
        name=lab.get(o.get('agentId'),'x').replace(':','-')
        wrap=lambda l: textwrap.fill(l,width=180,replace_whitespace=False,break_long_words=False) if len(l)>180 else l
        out=[]
        if 'findings' in r:
            out.append('# '+name); out.append('SÚHRN: '+str(r.get('summary'))); out.append('')
            for f in r.get('findings',[]):
                out.append('## %s %s %s | %s' % (f.get('id'), f.get('severity'), f.get('kind'), f.get('where')))
                out.append('PROBLÉM: '+str(f.get('problem')))
                out.append('DÔKAZ: '+str(f.get('evidence')))
                out.append('ÚPRAVA: '+str(f.get('proposed_edit'))); out.append('')
            out.append('OVERENÉ: '+str(r.get('checked'))); out.append('NEOVERENÉ: '+str(r.get('not_checked')))
            open(sys.argv[2]+'/'+name+'.md','w',encoding='utf-8').write('\n'.join(wrap(l) for l in out))
            open(sys.argv[2]+'/'+name+'-pokrytie.md','w',encoding='utf-8').write(str(r.get('coverage')))
            print(name, 'nálezov', len(r.get('findings',[])), [f.get('severity') for f in r.get('findings',[])])
        elif 'verdicts' in r:
            out.append('# '+name); out.append('SÚHRN: '+str(r.get('summary'))); out.append('')
            for v in r.get('verdicts',[]):
                out.append('## %s platí=%s %s' % (v.get('id'), v.get('valid'), v.get('severity','')))
                out.append('PREČO: '+str(v.get('why')))
                out.append('DÔKAZ: '+str(v.get('evidence')))
                out.append('ÚPRAVA: '+str(v.get('final_edit'))); out.append('')
            for i,m in enumerate(r.get('missed',[]) or []):
                out.append('## DOPLNENÉ-%d %s | %s' % (i+1, m.get('severity'), m.get('where')))
                out.append('PROBLÉM: '+str(m.get('problem')))
                out.append('DÔKAZ: '+str(m.get('evidence')))
                out.append('ÚPRAVA: '+str(m.get('proposed_edit'))); out.append('')
            open(sys.argv[2]+'/'+name+'.md','w',encoding='utf-8').write('\n'.join(wrap(l) for l in out))
            vs=r.get('verdicts',[])
            print(name,'verdiktov',len(vs),'platí',sum(1 for v in vs if v.get('valid')),'neplatí',sum(1 for v in vs if not v.get('valid')),'doplnené',len(r.get('missed',[]) or []))
