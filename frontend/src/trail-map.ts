import { Component, Input, Output, EventEmitter, AfterViewInit, OnChanges, OnDestroy, ViewChild, ElementRef } from '@angular/core';
import * as L from 'leaflet';
@Component({selector:'trail-map',standalone:true,template:'<div #canvas class="trail-map" aria-label="Carte du sentier"></div>'})
export class TrailMap implements AfterViewInit, OnChanges, OnDestroy {
  @ViewChild('canvas') canvas!:ElementRef<HTMLDivElement>;
  @Input() center:number[]=[45.5,-75.8];
  @Input() paths:number[][][]=[];
  @Input() meeting:number[]=[];
  @Input() selectable=false;
  @Output() chosen=new EventEmitter<number[]>();
  private map?:L.Map; private overlay?:L.LayerGroup;
  ngAfterViewInit(){
    this.map=L.map(this.canvas.nativeElement,{scrollWheelZoom:false}).setView([45.5,-75.8],13);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{attribution:'&copy; OpenStreetMap contributors',maxZoom:19}).addTo(this.map);
    this.overlay=L.layerGroup().addTo(this.map);
    this.map.on('click',(event:L.LeafletMouseEvent)=>{if(this.selectable)this.chosen.emit([event.latlng.lat,event.latlng.lng]);});
    this.draw();
  }
  ngOnChanges(){this.draw();}
  private draw(){
    if(!this.map||!this.overlay)return;
    this.overlay.clearLayers();
    const bounds:L.LatLngTuple[]=[];
    for(const path of this.paths||[]){const points=path.map(c=>[c[0],c[1]] as L.LatLngTuple);if(points.length){L.polyline(points,{color:'#286c43',weight:5}).addTo(this.overlay);bounds.push(...points);}}
    const c=this.center as L.LatLngTuple;
    if(c.length===2&&c.every(Number.isFinite)){L.circleMarker(c,{color:'#245b7a',radius:5}).bindTooltip('Départ CCN').addTo(this.overlay);bounds.push(c);}
    const m=this.meeting as L.LatLngTuple;
    if(m.length===2&&m.every(Number.isFinite)){L.circleMarker(m,{color:'#a03a30',radius:9,fillOpacity:1}).bindTooltip('Rendez-vous').addTo(this.overlay);bounds.push(m);}
    if(bounds.length>1)this.map.fitBounds(L.latLngBounds(bounds),{padding:[22,22],maxZoom:16});else if(bounds.length)this.map.setView(bounds[0],14);
  }
  ngOnDestroy(){this.map?.remove();}
}
