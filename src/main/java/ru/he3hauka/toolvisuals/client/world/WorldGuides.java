package ru.he3hauka.toolvisuals.client.world;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import ru.he3hauka.toolvisuals.client.ToolVisualsClient;
import ru.he3hauka.toolvisuals.client.config.color.ColorStyle;
import ru.he3hauka.toolvisuals.client.navigation.gps.Gps;
import ru.he3hauka.toolvisuals.client.optimization.geometry.LineMesh;
import ru.he3hauka.toolvisuals.client.optimization.scene.NearbyEntities;
import ru.he3hauka.toolvisuals.client.presents.ToolPresents;
import ru.he3hauka.toolvisuals.client.projectile.ProjectilePrediction;
import ru.he3hauka.toolvisuals.client.render.CustomHitboxes;
import ru.he3hauka.toolvisuals.client.waypoint.Waypoints;

import static ru.he3hauka.toolvisuals.client.module.VisualModule.*;
import static ru.he3hauka.toolvisuals.client.module.VisualSetting.*;
import static ru.he3hauka.toolvisuals.client.world.VisualWorld.*;

final class WorldGuides {
    static void extract(Minecraft client, LineMesh strokes, float partial) {
        var config = ToolVisualsClient.CONFIG;
        for(var marker:Gps.visibleMarkers(client)) {
            var gps=marker.target();
            var position=new Vec3(gps.x(),gps.y(),gps.z());
            line(strokes,position,position.add(0,3,0),0xc0bda5ff,2);
            ring(strokes,position.add(0,.025,0),RIGHT,FORWARD,.4,0xbda5ff,.85f,1.5f);
        }
        if(config.flag(PRESENTS_ROUTE)) {
            var presents=ToolPresents.route();
            for(int index=0;index<Math.min(4,presents.size());index++) {
                var point=presents.get(index);
                var position=new Vec3(point.x()+.5,point.y()+.05,point.z()+.5);
                ring(strokes,position,RIGHT,FORWARD,.65,0xbda5ff,index==0?.95f:.45f,index==0?2:1.25f);
                line(strokes,position,position.add(0,index==0?2:1,0),index==0?0xd0bda5ff:0x708aa2b8,1.5f);
                if(index>0) {
                    var previous=presents.get(index-1);
                    line(strokes,new Vec3(previous.x()+.5,previous.y()+.1,previous.z()+.5),position.add(0,.05,0),0x608aa2b8,1.5f);
                }
            }
        }
        for(var path:ProjectilePrediction.paths(partial)) {
            int color=0xe0000000|config.color(PREDICT_COLOR);float width=config.number(PREDICT_WIDTH);
            for(int i=1;i<path.points.size();i++)line(strokes,path.points.get(i-1),path.points.get(i),color,width);
            if(path.hit!=null&&config.flag(PREDICT_LANDING)) {
                Vec3 right=RIGHT,up=FORWARD;
                if(path.hit instanceof BlockHitResult hit) {
                    var axis=hit.getDirection().getAxis();
                    if(axis==Direction.Axis.X){right=new Vec3(0,1,0);up=FORWARD;}
                    else if(axis==Direction.Axis.Z){right=RIGHT;up=new Vec3(0,1,0);}
                }
                var center=path.hit.getLocation();
                if(path.hit instanceof BlockHitResult hit)center=center.add(Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i()).scale(.015));
                ring(strokes,center,right,up,.22,color&0xffffff,.9f,width);
            }
        }
        if(config.active(WAYPOINTS)&&config.flag(WAYPOINT_BEAM)) {
            double range=config.value(WAYPOINT_RANGE);
            for(var point:ToolVisualsClient.WAYPOINTS.entries(Waypoints.context())) {
                var pos=new Vec3(point.x,point.y,point.z);
                if(!point.enabled||!point.dimension.equals(Waypoints.dimension())||point.death&&!config.flag(WAYPOINT_DEATH)
                        ||pos.distanceToSqr(client.player.position())>range*range)continue;
                int pointColor=point.style.sample(ColorStyle.clock(),0);
                line(strokes,pos,pos.add(0,3,0),0xb0000000|pointColor,2);
                ring(strokes,pos.add(0,.025,0),RIGHT,FORWARD,.35,pointColor,.8f,1.5f);
            }
        }
        if (CustomHitboxes.visible(client, config)) {
            var parts=CustomHitboxes.parts(config);
            var colors=new EnumMap<CustomHitboxes.Part,Integer>(CustomHitboxes.Part.class);
            for(var part:parts)colors.put(part,Math.round(config.number(HITBOX_OPACITY)*255)<<24|config.color(part.color));
            float width = config.number(HITBOX_LINE_WIDTH);
            int count = 0;
            for (var entity : NearbyEntities.get(client)) {
                if(parts.isEmpty())break;
                if (!CustomHitboxes.selected(entity) || entity.distanceToSqr(client.player) > 4096) continue;
                var bounds=entity.getBoundingBox().move(entity.getPosition(partial).subtract(entity.position()));
                CustomHitboxes.emit(bounds,entity.getEyePosition(partial),entity.getViewVector(partial),parts,
                        (part,ax,ay,az,bx,by,bz)->strokes.line(ax,ay,az,bx,by,bz,colors.get(part),width));
                if (++count >= 256) break;
            }
        }
    }

    private static void line(LineMesh strokes,Vec3 from,Vec3 to,int color,float width){strokes.line(from.x,from.y,from.z,to.x,to.y,to.z,color,width);}
}
