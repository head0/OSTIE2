# The map workshop (Hugo's PC)

Maps are built on Hugo's PC, inside WSL (a small Ubuntu inside Windows), with the same `build.sh` and the same tools as the GitHub workflow *Build one region*. Set up on 11/12/2026 (block W1). It builds and keeps files; it publishes nothing.

## What is installed, and where

| What | Where |
| --- | --- |
| Ubuntu 24.04 in WSL (user `h`) | its disk file is `D:\WSL\Ubuntu-24.04\ext4.vhdx` (moved off C:) |
| WSL memory: 26 GB, all processors | `%UserProfile%\.wslconfig` (`[wsl2]`, `memory=26GB`) |
| Tools, same as the workflow | GDAL 3.8.4, tippecanoe 2.49, jq, 7-zip and Java 25 (Ubuntu packages); `pmtiles` 1.31.0 (the repository's `install_pmtiles.sh`, checksum checked); Python tools in `/home/h/ostie/venv` from `requirements.txt` |
| The build scripts | `/home/h/ostie/maps`, a read-only clone of `head0/OSTIE-Maps` (no credentials in WSL, nothing is pushed from there) |
| The work (maps, grids, logs) | `/home/h/ostie/work-<region>`, inside WSL's own disk, never under `/mnt` |
| Kept downloads (OpenStreetMap extracts) | `H:\OSTIE-data\downloads` (`/mnt/h/OSTIE-data/downloads`) |
| Finished maps | `H:\OSTIE-data\out\<region>` |

## Open it

In a Windows terminal: `wsl -d Ubuntu-24.04`. It opens in `/mnt/c/Users/H`: `cd ~/ostie` first.

## Build one region

```bash
cd ~/ostie && ./build-region.sh luxembourg
```

(any `id` of `regions.json`; for a region of the trial file: `FILE=regions-trial.json ./build-region.sh grand-est`). It updates the clone (`git pull`, read-only), builds with `build.sh` while sampling time, disk and memory every 20 s, prints the figures per step, then copies the files to `H:\OSTIE-data\out\<region>`: the map, relief, contours, names, `catalogue.json`, `TOOLS` (versions used), the figures and the usage log. Long builds: start it with `nohup ./build-region.sh <id> > ~/ostie/last.log 2>&1 &` and close the window; the figures are in `~/ostie/figures-<region>.txt`. Keep a WSL window open meanwhile: Windows may stop an idle WSL.

The script is in `OSTIE-Maps` (`build-region.sh`, see *Several regions in a row*).

## How the downloads are kept

`build.sh` with `KEEP_INPUTS=1` leaves the OpenStreetMap extracts (Geofabrik) in its `pbf` folder, which is a link to `H:\OSTIE-data\downloads`, and it skips a file that is already there. So the second build of a region does not download its extract again. To get a fresher one, delete the file. IGN's files are kept too, in `H:\OSTIE-data\downloads\ign` (from Normandie on, 12/12/2026): the BD TOPO archives and the RGE ALTI blocks, taken from there next time; a file takes its name only once it is whole. Nothing is added under 300 GB free on H:, and nothing is deleted by the scripts. A kept block does not follow IGN's updates: delete `ign\elevation` to fetch afresh. Not kept: the Protomaps base map (read in pieces by `pmtiles extract`), the Copernicus and Luxembourg elevation.

## What big regions showed (Grand Est and PACA, 12/12/2026)

- About 2 hours each (Grand Est 2 h 09, Provence-Alpes-Côte d'Azur 2 h 08) since the elevation blocks come 3 at a time. Peak memory up to 11 GB, peak disk 60 to 76 GB.
- A refused IGN block is retried 10 times (C5c). If the build still fails, run it again; what was already downloaded whole is not fetched again.
- A failed build leaves `~/ostie/work-<region>` (tens of GB) in WSL until the next build of that region removes it: delete it by hand if unused.
- The Linux disk file `D:\WSL\Ubuntu-24.04\ext4.vhdx` grows with the work and does not shrink by itself.
- To build from a branch of `OSTIE-Maps`: `git -C ~/ostie/maps checkout <branch>` first, and go back to `main` afterwards.

## Several regions in a row

`build-region.sh` and `build-queue.sh` are in `OSTIE-Maps` (pull request #16 until it is merged), so WSL's clone holds them: `cd ~/ostie && maps/build-queue.sh corse bretagne`. Each region is checked; its work folder is deleted only if the checks pass; a failure does not stop the next one; the queue stops if D: has less than 100 GB free. To keep it running after closing windows, start it from Windows: `Start-Process -WindowStyle Hidden wsl.exe -ArgumentList '-d','Ubuntu-24.04','--','bash','/home/h/ostie/start-queue.sh'`. The PC must stay on and awake.

## Undo everything

1. `wsl --unregister Ubuntu-24.04` (deletes the distribution and its disk file, the Linux side is gone).
2. Delete `D:\WSL` and `H:\OSTIE-data`.
3. Delete `%UserProfile%\.wslconfig`.

## Not there yet

- Building from the kept downloads without the network (the script still asks IGN which edition is the latest).
- Uploading to a release: stays Hugo's call (`gh release upload`, then *Publish maps* is not involved).
- A monthly run, and a build that skips regions whose sources did not change.
- Sources in `bdtopo` (France) were not tried here: they need what `sources/bdtopo.sh` lists.
- WSL copies the Windows `PATH` into Linux (default); harmless, nothing uses it.
