"""Merge Jua into the latest generated server resource pack, preserving icon providers."""
import argparse
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
import json

def merge(base,font,output):
    paths=[Path(x).resolve() for x in (base,font,output)]
    if len(set(paths))!=3:raise ValueError('입력과 출력 파일 경로를 다르게 지정하세요.')
    if paths[2].exists():raise FileExistsError('출력 파일이 이미 있습니다. 새 파일명을 지정하세요.')
    target='assets/minecraft/font/default.json'
    with ZipFile(base) as old,ZipFile(font) as add:
        if old.testzip() or add.testzip():raise ValueError('ZIP 검증 실패')
        defaults=json.loads(old.read(target)) if target in old.namelist() else {'providers':[{'type':'reference','id':'minecraft:include/space'},{'type':'reference','id':'minecraft:include/default','filter':{'uniform':False}},{'type':'reference','id':'minecraft:include/unifont'}]}
        p=json.loads(add.read(target))['providers'][0]
        previous=defaults.get('providers')
        if not isinstance(previous,list):raise ValueError('기존 기본 폰트 providers를 확인하세요.')
        defaults['providers']=[p]+[item for item in previous if item.get('file')!=p['file']]
        patch={n:add.read(n) for n in add.namelist() if n.startswith('assets/winterfont/') or n.startswith('licenses/')}
        patch[target]=json.dumps(defaults,ensure_ascii=False,indent=2).encode()
        for n,content in patch.items():
            if n in old.namelist() and n!=target and old.read(n)!=content:raise ValueError('기존 경로와 충돌: '+n)
        # Existing pack metadata and other namespaces belong to the input pack.
        temp=paths[2].with_suffix(paths[2].suffix+'.tmp')
        try:
            with ZipFile(temp,'w',ZIP_DEFLATED,compresslevel=9) as result:
                for info in old.infolist():
                    if info.filename not in patch:result.writestr(info,old.read(info.filename))
                for n,data in patch.items():result.writestr(n,data)
            with ZipFile(temp) as result:
                if result.testzip():raise ValueError('병합 ZIP 검증 실패')
            temp.replace(paths[2])
        finally:temp.unlink(missing_ok=True)

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('base',help='현재 서버가 배포하는 최종 ZIP')
    parser.add_argument('font',help='WinterJuaFont ZIP')
    parser.add_argument('output',help='새 병합 ZIP 경로')
    args=parser.parse_args()
    merge(args.base,args.font,args.output)
