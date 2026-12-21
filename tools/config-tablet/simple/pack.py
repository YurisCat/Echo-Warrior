"""Package only the offline demo and verified drawing references."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

from PIL import Image


def main():
    here = Path(__file__).resolve().parent
    folder = here.parents[2] / 'out/config-tablet/simple'
    refs = folder / 'reference'
    comparison = Image.new('RGBA', (2232, 720), '#0d1219')
    for x, prefix in [(24, 'mint'), (1128, 'blue')]:
        with Image.open(refs / f'{prefix}-main.png') as main_view:
            assert main_view.size == (1080, 672)
            comparison.alpha_composite(main_view, (x, 24))
    comparison.convert('RGB').save(folder / 'compare.png', optimize=True)
    output = folder / 'echo-admin-reference.zip'
    with ZipFile(output, 'w', compression=ZIP_DEFLATED) as archive:
        archive.write(here / 'README.md', 'README.md')
        for f in ['echo-admin.html', 'compare.png', 'mint.png', 'blue.png', 'hover.png', 'gear.png',
                  'select-hero.png', 'individual.png']:
            archive.write(folder / f, f)
        for f in sorted(refs.glob('*.png')):
            archive.write(f, f.relative_to(folder))
    with ZipFile(output) as archive:
        assert archive.testzip() is None
        print(output, len(archive.namelist()), 'files')


if __name__ == '__main__':
    main()
